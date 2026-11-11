#!/usr/bin/env python3
"""对专用权限演示环境做真实HTTP越权与凭据生命周期验证，绝不连接原业务库。"""
import argparse
import base64
import csv
import io
import json
from pathlib import Path
import uuid
import urllib.request
import sys
sys.dont_write_bytecode = True
from permission_demo import sql


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--state-dir', required=True, type=Path)
    args = parser.parse_args()
    state = json.loads((args.state_dir/'state.json').read_text())
    assert all(name.startswith('survey-permission-demo-') for name in state['containers'].values())
    base = 'http://127.0.0.1:8290'
    checks = []

    def check(condition, name):
        if not condition: raise AssertionError(name)
        checks.append(name)
        print('PASS:', name, flush=True)

    def call(path, token=None, method='GET', body=None, headers=None, origin=base):
        request_headers = dict(headers or {})
        if token: request_headers['Authorization'] = 'Bearer ' + token
        if body is not None: request_headers['Content-Type'] = 'application/json'
        request = urllib.request.Request(origin + path, headers=request_headers, method=method,
            data=None if body is None else json.dumps(body).encode())
        with urllib.request.urlopen(request, timeout=120) as response:
            payload = response.read()
            if 'application/json' in response.headers.get('Content-Type', ''):
                return json.loads(payload)
            return payload

    def ok(path, token=None, method='GET', body=None):
        result = call(path, token, method, body)
        if not isinstance(result, dict) or result.get('code') != 0:
            raise AssertionError(path + ': ' + str(result))
        return result.get('data')

    def login(username, password='admin123'):
        return ok('/api/auth/login', method='POST', body={'username': username, 'password': password})

    admin = login('admin')['token']
    check('system:user:allocate' in ok('/api/auth/me', admin)['permissions'], '管理员收到后端固定管理权限')
    tokens = {}
    for username, total, submitted, trend_rows in [('demo_province', 8, 5, 6), ('demo_city', 6, 4, 5),
                                                 ('demo_county', 4, 3, 4), ('demo_school', 2, 1, 1)]:
        user = login(username)
        token = user['token']
        tokens[username] = token
        options = ok('/api/org/questionnaires', token)
        check(any(item['id'] == 1 for item in options) and all(item['status'] == 1 for item in options),
              username + ' 问卷选项可用且只含辖区已发布问卷')
        overview = ok('/api/report/overview?questionnaireId=1', token)
        check(overview['total'] == total and overview['submitted'] == submitted, username + ' 汇总范围正确')
        regions = ok('/api/report/region?questionnaireId=1', token)
        check(sum(row['total'] for row in regions) == total and sum(row['submitted'] for row in regions) == submitted,
              username + ' 列表与计数范围一致')
        trend = ok('/api/report/trend?questionnaireId=1&bucket=hour', token)
        check(sum(row['count'] for row in trend) == trend_rows, username + ' 趋势无其他辖区记录')
        exported = call('/api/report/export?questionnaireId=1', token)
        rows = list(csv.DictReader(io.StringIO(exported.decode('utf-8-sig'))))
        check(sum(int(row['应填人数']) for row in rows) == total, username + ' 汇总导出与页面一致')
        check(all(row.get('orgId') and row.get('school') and row.get('city') for row in regions) and
              {row['机构ID'] for row in rows} == {row['orgId'] for row in regions},
              username + ' 页面和CSV保留同一机构ID及学校完整归属')
        check(not any(value in exported.decode() for value in ['演示学生', 'demo_student_', 'password']),
              username + ' 汇总文件不含个人资料或密码')

    viewer = tokens['demo_school']
    for path, method, body in [('/api/user/admin/list', 'GET', None), ('/api/user/page', 'GET', None),
            ('/api/exam/answer/page', 'GET', None), ('/api/exam/answer/1', 'GET', None),
            ('/api/exam/answer/export/tasks', 'POST', {}), ('/api/exam/answer-spool', 'GET', None),
            ('/api/user/admin/allocation', 'GET', None), ('/api/org', 'POST', {}),
            ('/api/questionnaire/1', 'PUT', {})]:
        check(call(path, viewer, method, body)['code'] == 403, '只读账号拒绝 ' + method + ' ' + path)
    forged = base64.b64encode(json.dumps({'userId': 1, 'role': 'admin'}).encode()).decode()
    result = call('/api/report/overview?questionnaireId=1&orgId=103001&schoolOrgId=103001', viewer,
                  headers={'X-User-Info': forged, 'X-Internal-Caller': 'report', 'X-Internal-Token': 'forged'})
    check(result['code'] == 0 and result['data']['total'] == 2, '伪造身份头与请求辖区不能扩大范围')
    tree = ok('/api/org/tree', viewer)
    check(len(tree) == 1 and tree[0]['name'] == '演示学校A', '学校机构树不返回其他辖区')
    check(call('/inner/org/schools?questionnaireId=1', origin='http://127.0.0.1:8291')['code'] == 403,
          '内部接口拒绝缺少服务凭据')
    internal = {'X-Internal-Caller': 'exam', 'X-Internal-Token': state['innerTokens']['exam']}
    check(call('/inner/org/schools?questionnaireId=1', headers=internal, origin='http://127.0.0.1:8291')['code'] != 0,
          '仅有服务凭据不能代替原用户身份')
    profile = ok('/api/auth/me', viewer)
    internal['X-User-Info'] = base64.b64encode(json.dumps({**profile, 'permissions': None}).encode()).decode()
    check(call('/inner/org/user-ids?questionnaireId=1&schoolOrgId=103001&afterId=0', headers=internal,
               origin='http://127.0.0.1:8291')['code'] == 403, '内部调用也不能查询原用户辖区外学校')

    suffix = uuid.uuid4().hex[:8]
    fixture_orgs = [ok('/api/org', admin, 'POST', {'parentId': 1000011, 'type': 'school',
        'code': 'smoke-' + label + '-' + suffix, 'name': '验收学校' + label + '-' + suffix})
        for label in ['A', 'B', 'C']]
    request = {'orgIds': fixture_orgs[:2], 'requestId': uuid.uuid4().hex}
    preview = ok('/api/user/admin/allocation/preview', admin, 'POST', request)
    fresh = sum(item['outcome'] == 'create' for item in preview)
    batch = ok('/api/user/admin/allocation', admin, 'POST', request)
    check(batch['created'] == fresh, '分配与预览匹配，不重置已有账号')
    retry = ok('/api/user/admin/allocation', admin, 'POST', request)
    check(batch['id'] == retry['id'], '同一请求重试复用批次，不重复建号')
    reused = {**request, 'orgIds': [fixture_orgs[2]]}
    check(call('/api/user/admin/allocation', admin, 'POST', reused)['code'] != 0, '同一幂等键不能换目标机构')
    another = ok('/api/user/admin/allocation', admin, 'POST', {**request, 'requestId': uuid.uuid4().hex})
    check(another['created'] == 0 and another['skipped'] == 2, '新批次跳过两个已有机构账号')
    path = '/api/user/admin/allocation/' + batch['id'] + '/download'
    check(call(path, admin, 'POST', {'password': 'wrong-password'})['code'] == 403, '初始凭据下载需要管理员二次认证')
    if fresh:
        credential_file = call(path, admin, 'POST', {'password': 'admin123'})
        credentials = list(csv.DictReader(io.StringIO(credential_file.decode('utf-8-sig'))))
        check(len({row['初始密码'] for row in credentials}) == len(credentials), '每个新账号独立随机初始密码')
        for row in credentials:
            user = login(row['登录账号'], row['初始密码'])
            check(not user['mustChangePassword'] and 'survey:report:view' in user['permissions'],
                  '新分配账号首次登录直接获得辖区只读权限，不强制改密')
            old = user['token']
            check(call('/api/report/overview?questionnaireId=1', old)['code'] == 0, '初始密码登录可直接查询辖区业务接口')
            new_password = 'DemoReadonly!2026'
            ok('/api/auth/password', old, 'PUT', {'oldPassword': row['初始密码'], 'newPassword': new_password})
            check(call('/api/auth/me', old)['code'] == 401, '主动改密后旧会话立即失效')
            user = login(row['登录账号'], new_password)
            check(not user['mustChangePassword'] and 'survey:report:view' in user['permissions'], '新密码登录后恢复辖区只读权限')
        target = next(item for item in batch['items'] if item['orgId'] == str(fixture_orgs[0]))
        changed = login(target['username'], 'DemoReadonly!2026')
        all_users = ok('/api/user/admin/list', admin)
        account = next(item for item in all_users if item['username'] == target['username'])
        conflict = call('/api/user/admin/' + account['id'], admin, 'PUT',
                        {'role': 'viewer', 'realName': '不应保存的修改', 'orgId': fixture_orgs[1]})
        check(conflict['code'] == 1000 and '该机构已分配账号' in conflict['message'],
              '转绑已占用机构返回明确业务提示而非服务器错误')
        retained = next(item for item in ok('/api/user/admin/list', admin) if item['id'] == account['id'])
        check(retained['orgId'] == account['orgId'] and retained['realName'] == account['realName'] and
              call('/api/auth/me', changed['token'])['code'] == 0,
              '转绑冲突不修改原机构和姓名，也不吊销原会话')
        ok('/api/user/admin/' + account['id'], admin, 'PUT',
           {'role': 'viewer', 'realName': account['realName'], 'orgId': fixture_orgs[0]})
        check(call('/api/auth/me', changed['token'])['code'] == 0, '同机构编辑排除自身账号，不误报占用或吊销会话')
        ok('/api/user/admin/' + account['id'], admin, 'PUT', {'role': 'viewer', 'realName': '演示调整归属', 'orgId': fixture_orgs[2]})
        check(call('/api/auth/me', changed['token'])['code'] == 401, '调整机构后旧会话立即失效')
        changed = login(target['username'], 'DemoReadonly!2026')
        check(changed['orgId'] == str(fixture_orgs[2]) and
              ok('/api/report/region?questionnaireId=1', changed['token'])[0]['school'] == '验收学校C-' + suffix,
              '重新登录后只读新机构数据')
        reallocated = ok('/api/user/admin/allocation', admin, 'POST',
                         {'orgIds': [fixture_orgs[0]], 'requestId': uuid.uuid4().hex})
        check(reallocated['created'] == 1 and reallocated['items'][0]['username'] != target['username'],
              '原账号转隶后原机构可重新分配，不与旧登录名冲突')
        ok('/api/user/admin/' + account['id'] + '/status?status=0', admin, 'PUT')
        check(call('/api/auth/me', changed['token'])['code'] == 401, '停用账号立即吊销旧会话')
        check(call('/api/auth/login', method='POST', body={'username': target['username'], 'password': 'DemoReadonly!2026'})['code'] == 403,
              '停用账号不能重新登录')
        ok('/api/user/admin/' + account['id'] + '/status?status=1', admin, 'PUT')
        changed = login(target['username'], 'DemoReadonly!2026')
        ok('/api/user/admin/' + account['id'] + '/password', admin, 'PUT', {'password': 'ResetForDemo!2026'})
        check(call('/api/auth/me', changed['token'])['code'] == 401, '管理员重置密码立即吊销旧会话')
        check(not login(target['username'], 'ResetForDemo!2026')['mustChangePassword'], '重置密码后不强制首次改密')
        sql(state, 'USE survey_auth; UPDATE sys_user SET must_change_password=1 WHERE id=' + account['id'] + ';')
        legacy = login(target['username'], 'ResetForDemo!2026')
        check(not legacy['mustChangePassword'] and ok('/api/auth/me', legacy['token'])['mustChangePassword'] is False,
              '旧账号待改密标记也不触发强制改密，登录与本人资料一致')
    sql(state, "USE survey_auth; UPDATE sys_account_allocation SET expires_at=DATE_SUB(NOW(), INTERVAL 1 HOUR) WHERE id=" + batch['id'] + ';')
    check(call(path, admin, 'POST', {'password': 'admin123'})['code'] != 0, '初始凭据到期后不能下载')
    check(call('/api/user/admin/1/status?status=0', admin, 'PUT')['code'] != 0, '禁止管理员停用自己')
    check(call('/api/user/admin/1', admin, 'PUT', {'role': 'viewer', 'orgId': 1000001})['code'] != 0,
          '禁止管理员取消自身管理员身份')

    same_name = ok('/api/org', admin, 'POST', {'parentId': 1000012, 'type': 'school',
        'code': 'same-name-' + suffix, 'name': '演示学校A'})
    try:
        regions = ok('/api/report/region?questionnaireId=1', tokens['demo_province'])
        same_rows = [row for row in regions if row.get('school') == '演示学校A']
        check(len(same_rows) == 2 and len({row['area'] for row in same_rows}) == 2 and
              len({row['orgId'] for row in same_rows}) == 2,
              '跨区县同名学校明细保留不同机构ID和完整市州区县展示')
        exported = call('/api/report/export?questionnaireId=1', tokens['demo_province'])
        csv_rows = [row for row in csv.DictReader(io.StringIO(exported.decode('utf-8-sig')))
                    if row['学校'] == '演示学校A']
        check(len(csv_rows) == 2 and {row['机构ID'] for row in csv_rows} == {row['orgId'] for row in same_rows} and
              {row['区县'] for row in csv_rows} == {'演示甲区', '演示乙区'},
              'CSV中跨区县同名学校可按机构ID和区县明确区分')
        check(len(ok('/api/report/region?questionnaireId=1', viewer)) == 1 and
              ok('/api/report/region?questionnaireId=1', viewer)[0]['orgId'] == '101001',
              '增加同名展示字段后学校账号仍不能读取其他辖区')
    finally:
        sql(state, 'USE survey_auth; DELETE FROM sys_org WHERE id=' + str(same_name) + ';')

    ambiguous = ok('/api/org', admin, 'POST', {'parentId': 1000011, 'type': 'school',
        'code': 'ambiguous-' + uuid.uuid4().hex, 'name': '演示学校A'})
    try:
        check(call('/api/report/overview?questionnaireId=1', viewer)['code'] == 403, '同地区同名学校歧义时拒绝查询，不猜测合并')
    finally:
        sql(state, 'USE survey_auth; DELETE FROM sys_org WHERE id=' + str(ambiguous) + ';')
    sql(state, 'USE survey_auth; UPDATE sys_org SET status=0 WHERE id=1000011;')
    try:
        check(call('/api/report/overview?questionnaireId=1', viewer)['code'] == 403, '上级机构停用时拒绝辖区查询')
        check(call('/api/auth/login', method='POST', body={'username': 'demo_school', 'password': 'admin123'})['code'] == 403,
              '上级机构停用时拒绝登录')
    finally:
        sql(state, 'USE survey_auth; UPDATE sys_org SET status=1 WHERE id=1000011;')
    # 只清理本次创建的专用验收机构/账号；保留非敏感批次审计，已在上面验证凭据到期。
    fixture_ids = ','.join(str(value) for value in fixture_orgs)
    sql(state, 'USE survey_auth; DELETE FROM sys_user WHERE org_id IN (' + fixture_ids + '); '
        'DELETE FROM sys_org WHERE id IN (' + fixture_ids + ');')
    result = {'passed': len(checks), 'checks': checks, 'environment': 'dedicated permission demo only'}
    (args.state_dir/'smoke-results.json').write_text(json.dumps(result, ensure_ascii=False, indent=2))
    print('\nALL PASSED:', len(checks), 'checks; original business databases untouched')


if __name__ == '__main__':
    main()
