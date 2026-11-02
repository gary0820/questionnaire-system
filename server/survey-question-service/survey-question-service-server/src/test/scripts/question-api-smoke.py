#!/usr/bin/env python3
"""Local-only HTTP/MySQL/Redis smoke test. Creates and deletes only its own questionnaire."""

import base64
import copy
import json
import os
import socket
import statistics
import time
import uuid
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from urllib.error import URLError
from urllib.parse import urlparse
from urllib.request import Request, urlopen


BASE = os.environ.get('QUESTION_BASE_URL', 'http://127.0.0.1:8192').rstrip('/')
if urlparse(BASE).hostname not in {'127.0.0.1', 'localhost'}:
    raise SystemExit('This smoke test is restricted to a local question service, not a public gateway.')
TOKEN = os.environ.get('QUESTION_INNER_TOKEN')
if not TOKEN:
    raise SystemExit('Set QUESTION_INNER_TOKEN to the local auth caller token from Nacos survey-service.yaml.')
CALLER = os.environ.get('QUESTION_INNER_CALLER', 'auth')
INNER = {'X-Internal-Caller': CALLER, 'X-Internal-Token': TOKEN}
FIXTURE = next(parent / 'docs/question/questionnaire-sample.json'
               for parent in Path(__file__).resolve().parents
               if (parent / 'docs/question/questionnaire-sample.json').exists())
PAPER = json.loads(FIXTURE.read_text())
GUARDED_FILL = (Path(__file__).resolve().parents[2] / 'main/resources/redis/questionnaire-paper-fill.lua').read_text()
CHECKS = []
LOAD_REQUESTS = int(os.environ.get('QUESTION_CACHE_LOAD_REQUESTS', '0'))
LOAD_WORKERS = int(os.environ.get('QUESTION_CACHE_LOAD_WORKERS', '32'))
if not 0 <= LOAD_REQUESTS <= 20000 or not 1 <= LOAD_WORKERS <= 128:
    raise SystemExit('Use 0..20000 load requests and 1..128 workers; this is a bounded local test.')


def identity(role):
    data = {'userId': 1, 'username': 'question-local-smoke', 'role': role}
    return {'X-User-Info': base64.b64encode(json.dumps(data).encode()).decode()}


ADMIN = identity('admin')


def api(method, path, body=None, headers=None, expected=0):
    data = None if body is None else json.dumps(body, ensure_ascii=False).encode()
    request = Request(BASE + path, data=data,
                      headers={'Content-Type': 'application/json', **(ADMIN if headers is None else headers)},
                      method=method)
    with urlopen(request, timeout=20) as response:
        result = json.load(response)
    if result.get('code') != expected:
        raise AssertionError(f'{method} {path}: expected code {expected}, got {result.get("code")}: '
                             + str(result.get('message')))
    return result.get('data')


def redis(*parts):
    payload = f'*{len(parts)}\r\n'.encode()
    for part in parts:
        encoded = str(part).encode()
        payload += f'${len(encoded)}\r\n'.encode() + encoded + b'\r\n'
    with socket.create_connection(('127.0.0.1', 6379), timeout=5) as connection:
        connection.sendall(payload)
        with connection.makefile('rb') as stream:
            line = stream.readline()
            if line.startswith(b'+'):
                return line[1:].decode().rstrip('\r\n')
            if line.startswith(b':'):
                return int(line[1:])
            if line.startswith(b'$'):
                size = int(line[1:])
                return None if size < 0 else stream.read(size).decode()
            raise AssertionError('Unexpected Redis response type')


def check(name):
    CHECKS.append(name)
    print('PASS: ' + name)


def assert_no_snapshot(key):
    value = redis('GET', key)
    assert value is None or value.startswith('!question-cache-fence:'), 'Published snapshot still readable in Redis'


for attempt in range(90):
    try:
        api('GET', '/api/questionnaire/list', headers={}, expected=401)
        break
    except (OSError, URLError):
        time.sleep(1)
else:
    raise SystemExit('Local question service did not become ready.')

questionnaire_id = None
cache_key = None
try:
    api('GET', '/api/questionnaire/list', headers=identity('viewer'), expected=403)
    api('POST', '/api/questionnaire', {'name': 'not-created', 'allowMultiple': 1, 'sortNo': 0},
        headers=identity('viewer'), expected=403)
    api('GET', '/api/questionnaire/list', headers=identity('examinee'), expected=403)
    api('POST', '/inner/questionnaire/names', [], headers={}, expected=403)
    api('GET', '/inner/questionnaire/1/paper', headers={}, expected=403)
    check('admin/viewer/examinee separation and internal credential enforcement')

    name = 'question-smoke-' + uuid.uuid4().hex[:12]
    questionnaire_id = api('POST', '/api/questionnaire', {'name': name, 'allowMultiple': 1, 'sortNo': 9000})
    qn = questionnaire_id
    cache_key = f'survey:question:paper:{qn}'
    api('POST', f'/api/questionnaire/{qn}/publish', expected=1000)
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=1000)
    briefs = api('POST', '/inner/questionnaire/names', [qn, None, qn, 2147483647], headers=INNER)
    assert len(briefs) == 1 and briefs[0]['id'] == qn and briefs[0]['status'] == 0
    check('draft creation, empty publication rejection and tolerant internal batch lookup')

    for invalid_id in ('0', '-1', 'abc', '2147483648'):
        api('GET', f'/inner/questionnaire/{invalid_id}/paper', headers=INNER, expected=400)
    empty = api('GET', f'/inner/questionnaire/{qn}/paper', headers=INNER)
    assert empty['id'] == qn and empty['status'] == 0 and empty['questions'] == [] and empty['rules'] == []
    assert_no_snapshot(cache_key)
    check('current-paper endpoint accepts empty drafts, rejects invalid IDs and does not fill published cache')

    invalid = copy.deepcopy(PAPER['questions'][0])
    invalid.pop('id')
    invalid['questionnaireId'] = qn
    invalid['options'][0]['key'] = 1
    api('POST', '/api/question', invalid, expected=400)
    invalid['options'][0]['key'] = 'A'
    invalid['qType'] = '1'
    api('POST', '/api/question', invalid, expected=400)
    invalid['qType'] = 1
    invalid['unexpected'] = True
    api('POST', '/api/question', invalid, expected=400)
    check('strict JSON rejects numeric option keys, string type IDs and unknown fields')

    id_map = {}
    definitions = {}
    for question in PAPER['questions']:
        request = copy.deepcopy(question)
        original = request.pop('id')
        request['questionnaireId'] = qn
        definitions[original] = request
        id_map[original] = api('POST', '/api/question', request)
    rows = api('GET', f'/api/question/list?questionnaireId={qn}')
    assert [row['qType'] for row in rows] == [1, 2, 3, 4, 5, 6]
    assert all('qNo' in row and 'qno' not in row and 'qtype' not in row for row in rows)
    listed = next(row for row in api('GET', '/api/questionnaire/list') if row['id'] == qn)
    assert listed['qnCount'] == 6
    check('six-type persistence/read-back and SQL-aggregated question count')

    rule = copy.deepcopy(PAPER['rules'][0])
    rule.pop('id')
    rule['sourceQuestionId'] = id_map[rule['sourceQuestionId']]
    rule['targetQuestionId'] = id_map[rule['targetQuestionId']]
    rule_id = api('POST', '/api/rule', rule)
    api('POST', '/api/rule', rule, expected=1000)
    changed_rule = {**rule, 'triggerValue': ' OTHER, A, OTHER '}
    api('PUT', f'/api/rule/{rule_id}', changed_rule)
    assert api('GET', f'/api/rule/list?questionnaireId={qn}')[0]['triggerValue'] == 'OTHER,A'
    api('PUT', f'/api/rule/{rule_id}', rule)
    broken_source = copy.deepcopy(definitions[100102])
    broken_source['options'] = broken_source['options'][:2]
    api('PUT', f'/api/question/{id_map[100102]}', broken_source, expected=1000)
    assert len(api('GET', f'/api/rule/list?questionnaireId={qn}')) == 1
    check('rule CRUD validation, trigger normalization and rollback on broken option references')

    api('PUT', f'/api/questionnaire/{qn}', {'name': name + '-edited', 'allowMultiple': 1,
                                          'sortNo': 9000, 'status': 0})
    api('POST', f'/api/questionnaire/{qn}/publish')
    published = api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER)
    assert len(published['questions']) == 6 and published['status'] == 1 and len(published['rules']) == 1
    assert len(json.loads(redis('GET', cache_key))['questions']) == 6
    assert redis('TTL', cache_key) > 0
    check('published whole-paper read and after-commit Redis snapshot with TTL')

    assert api('GET', f'/inner/questionnaire/{qn}/paper', headers=INNER) == published
    check('current-paper endpoint returns all six types, options, matrix configuration and rules')

    redis('DEL', cache_key)
    assert api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER) == published
    redis('SET', cache_key, '{invalid')
    assert api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER) == published
    assert len(json.loads(redis('GET', cache_key))['questions']) == 6
    check('cache miss and corrupt JSON recover from MySQL and refill Redis')

    if LOAD_REQUESTS:
        def read_paper(_):
            started = time.perf_counter()
            result = api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER)
            assert result == published
            return (time.perf_counter() - started) * 1000

        # 只对本脚本新建的卷制造冷启动，不删除其他问卷或登录会话的缓存。
        redis('DEL', cache_key)
        with ThreadPoolExecutor(max_workers=LOAD_WORKERS) as executor:
            list(executor.map(read_paper, range(LOAD_WORKERS)))
        assert len(json.loads(redis('GET', cache_key))['questions']) == 6
        started = time.perf_counter()
        with ThreadPoolExecutor(max_workers=LOAD_WORKERS) as executor:
            latencies = sorted(executor.map(read_paper, range(LOAD_REQUESTS)))
        elapsed = time.perf_counter() - started
        p95 = latencies[min(len(latencies) - 1, int(len(latencies) * 0.95))]
        print(f'LOCAL CACHE SAMPLE: requests={LOAD_REQUESTS}, workers={LOAD_WORKERS}, '
              f'rps={LOAD_REQUESTS / elapsed:.1f}, mean_ms={statistics.mean(latencies):.1f}, p95_ms={p95:.1f}')
        check('bounded concurrent cold/warm reads return identical published snapshots')

    api('PUT', f'/api/questionnaire/{qn}', {'name': name + '-edited', 'allowMultiple': 1,
                                          'sortNo': 9001, 'status': 1})
    assert api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER)['sortNo'] == 9001
    assert json.loads(redis('GET', cache_key))['sortNo'] == 9001
    api('PUT', f'/api/questionnaire/{qn}', {'name': name + '-metadata', 'allowMultiple': 0,
                                          'sortNo': 9001, 'status': 1})
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=1000)
    assert_no_snapshot(cache_key)
    meta = api('GET', f'/inner/questionnaire/{qn}/paper', headers=INNER)
    assert meta['status'] == 0 and meta['allowMultiple'] == 0 and meta['name'] == name + '-metadata'
    api('PUT', f'/api/questionnaire/{qn}', {'name': name + '-edited', 'allowMultiple': 1,
                                          'sortNo': 9000, 'status': 0})
    api('POST', f'/api/questionnaire/{qn}/publish')
    check('sort-only edits refresh published metadata; name/policy edits invalidate and return to draft')

    api('PUT', f'/api/rule/{rule_id}', {**rule, 'action': 2})
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=1000)
    assert_no_snapshot(cache_key)
    assert api('GET', f'/inner/questionnaire/{qn}/paper', headers=INNER)['rules'][0]['action'] == 2
    api('PUT', f'/api/rule/{rule_id}', rule)
    api('POST', f'/api/questionnaire/{qn}/publish')
    api('DELETE', f'/api/rule/{rule_id}')
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=1000)
    assert_no_snapshot(cache_key)
    api('POST', f'/api/questionnaire/{qn}/publish')
    assert api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER)['rules'] == []
    rule_id = api('POST', '/api/rule', rule)
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=1000)
    assert_no_snapshot(cache_key)
    api('POST', f'/api/questionnaire/{qn}/publish')
    published = api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER)
    check('rule update/delete/create invalidate published snapshots and republishing refreshes rules')

    api('PUT', f'/api/questionnaire/{qn}', {'name': name + '-edited', 'allowMultiple': 1,
                                          'sortNo': 9000, 'status': 2})
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=1000)
    assert_no_snapshot(cache_key)
    archived = api('GET', f'/inner/questionnaire/{qn}/paper', headers=INNER)
    assert archived['status'] == 2 and archived['questions'] == published['questions']
    assert archived['rules'] == published['rules']
    assert_no_snapshot(cache_key)
    listed = api('GET', '/api/questionnaire/list')
    assert [(row['sortNo'], row['id']) for row in listed] == sorted(
        (row['sortNo'], row['id']) for row in listed)
    assert next(row for row in listed if row['id'] == qn)['status'] == 2
    api('PUT', f'/api/questionnaire/{qn}', {'name': name + '-edited', 'allowMultiple': 1,
                                          'sortNo': 9000, 'status': 0})
    assert next(row for row in api('GET', '/api/questionnaire/list') if row['id'] == qn)['status'] == 0
    api('POST', f'/api/questionnaire/{qn}/publish')
    assert next(row for row in api('GET', '/api/questionnaire/list') if row['id'] == qn)['status'] == 1
    check('admin list includes draft/published/archived states in order; current paper reads archived definitions')
    check('archiving invalidates the published snapshot before further reads')

    original = copy.deepcopy(definitions[100103])
    text = {**original, 'qType': 4, 'options': [], 'scoreType': None, 'qNo': None, 'section': None}
    api('PUT', f'/api/question/{id_map[100103]}', text)
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=1000)
    row = next(row for row in api('GET', f'/api/question/list?questionnaireId={qn}') if row['id'] == id_map[100103])
    assert row['qNo'] is None and row['section'] is None and row['scoreType'] is None and row['matrixCfg'] is None
    assert_no_snapshot(cache_key)
    current = api('GET', f'/inner/questionnaire/{qn}/paper', headers=INNER)
    edited = next(row for row in current['questions'] if row['id'] == id_map[100103])
    assert current['status'] == 0 and edited['qType'] == 4 and edited['options'] == []
    assert edited['qNo'] is None and edited['scoreType'] is None
    assert_no_snapshot(cache_key)
    stale_fence = redis('GET', cache_key)
    api('PUT', f'/api/question/{id_map[100103]}', original)
    api('POST', f'/api/questionnaire/{qn}/publish')
    check('nullable SQL columns cleared, published edits return to draft, and snapshot invalidated')

    current_published = api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER)
    stale = {**published, 'name': 'stale-delayed-write'}
    assert redis('EVAL', GUARDED_FILL, 1, cache_key, stale_fence, json.dumps(stale), 86400000) == 0
    assert api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER) == current_published
    check('delayed old fill is fenced out after a newer publication')

    concurrent = {**definitions[100104], 'orderNo': 7, 'qNo': 'concurrent-test'}
    def create_same_order(_):
        request = Request(BASE + '/api/question', data=json.dumps(concurrent).encode(),
                          headers={'Content-Type': 'application/json', **ADMIN}, method='POST')
        with urlopen(request, timeout=20) as response:
            return json.load(response)

    with ThreadPoolExecutor(max_workers=2) as executor:
        results = list(executor.map(create_same_order, range(2)))
    assert sorted(result['code'] for result in results) == [0, 1000]
    extra_id = next(result['data'] for result in results if result['code'] == 0)
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=1000)
    assert_no_snapshot(cache_key)
    api('DELETE', f'/api/question/{extra_id}')
    check('concurrent duplicate order prevented without adding unique indexes')

    api('DELETE', f'/api/rule/{rule_id}')
    assert api('GET', f'/api/rule/list?questionnaireId={qn}') == []
    api('POST', '/api/rule', rule)
    api('POST', f'/api/questionnaire/{qn}/publish')
    api('DELETE', f'/api/question/{id_map[100104]}')
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=1000)
    assert_no_snapshot(cache_key)
    assert api('GET', f'/api/rule/list?questionnaireId={qn}') == []
    assert len(api('GET', f'/api/question/list?questionnaireId={qn}')) == 5
    check('physical question deletion also removes target-referencing rules')

    # Leave a rule in place to verify questionnaire deletion cascades in the application transaction.
    remaining_rule = {**rule, 'targetQuestionId': id_map[100105]}
    api('POST', '/api/rule', remaining_rule)
    api('POST', f'/api/questionnaire/{qn}/publish')
    api('DELETE', f'/api/questionnaire/{qn}')
    questionnaire_id = None
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=404)
    api('GET', f'/inner/questionnaire/{qn}/paper', headers=INNER, expected=404)
    assert api('POST', '/inner/questionnaire/names', [qn], headers=INNER) == []
    assert_no_snapshot(cache_key)
    assert redis('EVAL', GUARDED_FILL, 1, cache_key, stale_fence, json.dumps(stale), 86400000) == 0
    api('GET', f'/inner/questionnaires/{qn}/questions', headers=INNER, expected=404)
    redis('DEL', cache_key)
    assert redis('EVAL', GUARDED_FILL, 1, cache_key, stale_fence, json.dumps(stale), 86400000) == 0
    assert redis('EXISTS', cache_key) == 0
    check('physical questionnaire deletion and stale snapshot inaccessible')
finally:
    if questionnaire_id is not None:
        api('DELETE', f'/api/questionnaire/{questionnaire_id}')
        print('Cleaned up the temporary questionnaire after test failure.')
    if cache_key is not None:
        redis('DEL', cache_key)

print(f'Completed: {len(CHECKS)} local integration scenarios; temporary questionnaire removed.')
