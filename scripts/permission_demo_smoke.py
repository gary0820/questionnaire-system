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
    permissions = set(ok('/api/auth/me', admin)['permissions'])
    check({'survey:report:view', 'system:user:edit'} <= permissions, '管理员收到当前后台账号管理权限')
    check(not ({'system:user:add', 'system:user:allocate', 'system:user:history'} & permissions),
          '已下线的账号新增、批量分配和分配记录权限不再下发')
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
            ('/api/org', 'POST', {}),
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
    # 同名学校和停用机构的临时数据已在各自用例中清理。
    result = {'passed': len(checks), 'checks': checks, 'environment': 'dedicated permission demo only'}
    (args.state_dir/'smoke-results.json').write_text(json.dumps(result, ensure_ascii=False, indent=2))
    print('\nALL PASSED:', len(checks), 'checks; original business databases untouched')


if __name__ == '__main__':
    main()
