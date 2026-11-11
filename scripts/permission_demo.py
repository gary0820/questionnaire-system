#!/usr/bin/env python3
"""权限演示：独立容器/数据库、独立端口、临时配置；不读取或更改现有业务库/Nacos。

python3 scripts/permission_demo.py start --state-dir <仓库外目录>
python3 scripts/permission_demo.py restart --state-dir <同上>
python3 scripts/permission_demo.py stop --state-dir <同上>
"""
import argparse
import base64
import json
import os
from pathlib import Path
import secrets
import signal
import socket
import subprocess
import time
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
PORTS = {'web': 8092, 'gateway': 8290, 'auth': 8291, 'question': 8292, 'exam': 8293, 'report': 8294}
JARS = {
    'gateway': 'server/survey-gateway-service/target/survey-gateway-service-1.0.0.jar',
    **{name: f'server/survey-{name}-service/survey-{name}-service-server/target/survey-{name}-service-server-1.0.0.jar'
       for name in ['auth', 'question', 'exam', 'report']}
}


def run(args, text=None, required=True):
    result = subprocess.run(args, input=text, text=True, capture_output=True, cwd=ROOT)
    if required and result.returncode:
        raise RuntimeError(result.stdout + result.stderr)
    return result


def save(path, data):
    path.write_text(json.dumps(data, ensure_ascii=False, indent=2))
    path.chmod(0o600)


def wait_for(check, message, seconds=100):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        if check():
            print(message, flush=True)
            return
        time.sleep(1)
    raise RuntimeError(message + ' 超时，请检查演示目录中的日志')


def sql(state, text, required=True):
    return run(['docker', 'exec', '-i', '-e', 'MYSQL_PWD=' + state['dbPassword'], state['containers']['mysql'],
                'mysql', '-h127.0.0.1', '-uroot', '--default-character-set=utf8mb4', '-N', '-B'], text, required)


def refresh_dependency_ports(state, directory):
    # Docker 的随机宿主机端口在容器再次启动后可能变化，不能复用上次记录。
    for name, container_port in [('mysql', '3306'), ('redis', '6379'), ('rabbit', '5672')]:
        state[name + 'Port'] = int(run(['docker', 'port', state['containers'][name], container_port + '/tcp'])
                                  .stdout.strip().rsplit(':', 1)[1])
    save(directory/'state.json', state)


def wait_dependencies(state):
    wait_for(lambda: sql(state, 'SELECT 1;', False).returncode == 0, '独立MySQL已就绪')
    wait_for(lambda: run(['docker', 'exec', '-e', 'REDISCLI_AUTH=' + state['redisPassword'],
                         state['containers']['redis'], 'redis-cli', 'ping'], required=False).stdout.strip() == 'PONG',
             '独立Redis已就绪')
    wait_for(lambda: run(['docker', 'exec', state['containers']['rabbit'], 'rabbitmq-diagnostics', '-q',
                         'check_running'], required=False).returncode == 0, '独立RabbitMQ已就绪')


def initialize(state, directory):
    suffix = secrets.token_hex(3)
    state.update(dbPassword=secrets.token_urlsafe(24), redisPassword=secrets.token_urlsafe(24),
                 allocationKey=base64.b64encode(secrets.token_bytes(32)).decode(),
                 innerTokens={name: secrets.token_urlsafe(32) for name in ['auth', 'exam', 'report', 'question']},
                 containers={name: f'survey-permission-demo-{name}-{suffix}' for name in ['mysql', 'redis', 'rabbit']})
    save(directory/'state.json', state)
    volume = state['containers']['mysql'] + '-data'
    run(['docker', 'volume', 'create', '--label', 'survey.permission-demo=true', volume])
    run(['docker', 'run', '-d', '--name', state['containers']['mysql'], '--label', 'survey.permission-demo=true',
         '--mount', 'type=volume,src=' + volume + ',dst=/var/lib/mysql',
         '-e', 'TZ=Asia/Shanghai', '-e', 'MYSQL_ROOT_PASSWORD=' + state['dbPassword'], '-e', 'MYSQL_ROOT_HOST=%',
         '-p', '127.0.0.1::3306', 'mysql:8.4'])
    run(['docker', 'run', '-d', '--name', state['containers']['redis'], '--label', 'survey.permission-demo=true',
         '-p', '127.0.0.1::6379', 'redis:7.4.1', 'redis-server', '--requirepass', state['redisPassword']])
    run(['docker', 'run', '-d', '--name', state['containers']['rabbit'], '--label', 'survey.permission-demo=true',
         '-e', 'RABBITMQ_DEFAULT_USER=demo', '-e', 'RABBITMQ_DEFAULT_PASS=' + state['redisPassword'],
         '-p', '127.0.0.1::5672', 'rabbitmq:3.8-management'])
    refresh_dependency_ports(state, directory)
    wait_dependencies(state)
    sql(state, "SET GLOBAL time_zone = '+08:00';")
    for name in ['auth', 'question', 'exam']:
        sql(state, (ROOT/f'sql/survey_{name}.sql').read_text())
    # 以下清理仅发生在本脚本新建容器，不连接用户原有数据库。
    sql(state, """
USE survey_auth;
DELETE FROM exam_user;
INSERT INTO sys_org (id,parent_id,type,code,name) VALUES
(1000001,NULL,'province','demo-52','贵州省（权限演示）'),
(1000010,1000001,'city','demo-city-a','演示甲市'),(1000020,1000001,'city','demo-city-b','演示乙市'),
(1000011,1000010,'county','demo-county-a','演示甲区'),(1000012,1000010,'county','demo-county-b','演示乙区'),
(1000021,1000020,'county','demo-county-c','演示丙区'),
(101001,1000011,'school','demo-school-a','演示学校A'),(101002,1000011,'school','demo-school-b','演示学校B'),
(102001,1000012,'school','demo-school-c','演示学校C'),(103001,1000021,'school','demo-school-d','演示学校D');
INSERT INTO sys_user (id,username,real_name,password,role,status,org_id,must_change_password)
SELECT x.id,x.username,x.label,u.password,'viewer',1,x.org_id,0 FROM sys_user u JOIN (
SELECT 9001 AS id,'demo_province' AS username,'演示省级查看员' AS label,1000001 AS org_id
UNION ALL SELECT 9002,'demo_city','演示市级查看员',1000010
UNION ALL SELECT 9003,'demo_county','演示区县查看员',1000011
UNION ALL SELECT 9004,'demo_school','演示学校查看员',101001
) AS x ON u.username='admin';
""")
    schools = [('演示甲市', '演示甲区', '演示学校A'), ('演示甲市', '演示甲区', '演示学校B'),
               ('演示甲市', '演示乙区', '演示学校C'), ('演示乙市', '演示丙区', '演示学校D')]
    for index, (city, county, school) in enumerate(schools):
        for offset in [1, 2]:
            user_id = index * 2 + offset
            sql(state, f"""USE survey_auth; INSERT INTO exam_user
(id,username,password,real_name,school_name,city,county,grade,role_id,status)
SELECT {user_id},'demo_student_{user_id}','demo-only','演示学生{user_id}','{school}','{city}','{county}',
'五年级',id,1 FROM exam_role WHERE code='student_primary';""")
    for index, user_id in enumerate([1, 3, 3, 4, 6, 7]):
        sql(state, f"USE survey_exam; INSERT INTO answer (id,user_id,questionnaire_id,answers) VALUES ({index+1},{user_id},1,JSON_ARRAY());")
    private_key = directory/'jwt-private.pem'
    run(['openssl', 'genpkey', '-algorithm', 'RSA', '-pkeyopt', 'rsa_keygen_bits:2048', '-out', str(private_key)])
    private_key.chmod(0o600)
    public_key = directory/'jwt-public.pem'
    run(['openssl', 'pkey', '-in', str(private_key), '-pubout', '-out', str(public_key)])
    state['initialized'] = True
    save(directory/'state.json', state)


def configuration(state, directory, name):
    app_name = 'survey-gateway-service' if name == 'gateway' else f'survey-{name}-service-server'
    config = {
        'server.address': '127.0.0.1', 'server.port': PORTS[name], 'spring.application.name': app_name,
        'spring.cloud.nacos.config.enabled': 'false', 'spring.cloud.nacos.discovery.enabled': 'false',
        'spring.cloud.nacos.config.import-check.enabled': 'false', 'spring.cloud.sentinel.enabled': 'false',
        'spring.cloud.openfeign.sentinel.enabled': 'false',
        'spring.data.redis.host': '127.0.0.1', 'spring.data.redis.port': state['redisPort'],
        'spring.data.redis.password': state['redisPassword'], 'spring.data.redis.database': 0,
        'spring.jackson.date-format': 'yyyy-MM-dd HH:mm:ss', 'spring.jackson.time-zone': 'Asia/Shanghai',
        'logging.level.root': 'INFO', 'logging.level.com.guizhou.survey': 'INFO',
        'survey.inner.caller': name, 'survey.account-allocation.key': state['allocationKey'],
        'survey.export.directory': directory/'exports', 'springdoc.api-docs.enabled': 'false',
        'spring.cloud.openfeign.client.config.default.connect-timeout': 3000,
        'spring.cloud.openfeign.client.config.default.read-timeout': 60000,
        'spring.rabbitmq.host': '127.0.0.1', 'spring.rabbitmq.port': state['rabbitPort'],
        'spring.rabbitmq.username': 'demo', 'spring.rabbitmq.password': state['redisPassword'],
        'spring.rabbitmq.publisher-confirm-type': 'correlated', 'spring.rabbitmq.publisher-returns': 'true',
        'spring.rabbitmq.listener.simple.acknowledge-mode': 'manual',
        'mybatis-plus.mapper-locations': 'classpath*:/mapper/**/*.xml',
        'mybatis-plus.configuration.map-underscore-to-camel-case': 'true',
        'mybatis-plus.configuration.log-impl': 'org.apache.ibatis.logging.nologging.NoLoggingImpl',
        'spring.datasource.hikari.maximum-pool-size': 8, 'spring.datasource.hikari.minimum-idle': 1,
        'spring.datasource.hikari.connection-init-sql': "SET time_zone = '+08:00'",
    }
    for caller, token in state['innerTokens'].items():
        config['survey.inner.tokens.' + caller] = token
    for context, service in [('authUserClient', 'auth'), ('authOrgClient', 'auth'), ('questionClient', 'question'),
                             ('examReportClient', 'exam'), ('scopedReportClient', 'exam')]:
        config[f'spring.cloud.openfeign.client.config.{context}.url'] = 'http://127.0.0.1:' + str(PORTS[service])
    if name in ['auth', 'question', 'exam']:
        config.update({
            'spring.datasource.url': f'jdbc:mysql://127.0.0.1:{state["mysqlPort"]}/survey_{name}?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai',
            'spring.datasource.username': 'root', 'spring.datasource.password': state['dbPassword'],
            'spring.datasource.driver-class-name': 'com.mysql.cj.jdbc.Driver'
        })
    if name == 'auth':
        config['survey.jwt.private-key'] = base64.b64encode((directory/'jwt-private.pem').read_bytes()).decode()
        config['survey.jwt.expire-minutes'] = 720
    if name == 'gateway':
        config['survey.jwt.public-key'] = base64.b64encode((directory/'jwt-public.pem').read_bytes()).decode()
        routes = [
            ('auth-exam', 'auth', '/api/exam/login,/api/exam/logout,/api/exam/me,/api/exam/my-questionnaires,/api/exam/questionnaire/**,/api/exam/questionnaires'),
            ('auth', 'auth', '/api/auth/**,/api/user/**,/api/role/**,/api/org/**'),
            ('question', 'question', '/api/questionnaire/**,/api/question/**,/api/rule/**'),
            ('exam', 'exam', '/api/exam/**'), ('report', 'report', '/api/report/**')]
        for index, (route_id, service, paths) in enumerate(routes):
            prefix = f'spring.cloud.gateway.server.webflux.routes[{index}]'
            config[prefix + '.id'] = route_id
            config[prefix + '.uri'] = 'http://127.0.0.1:' + str(PORTS[service])
            config[prefix + '.predicates[0]'] = 'Path=' + paths
            if service == 'exam': config[prefix + '.filters[0]'] = 'StripPrefix=2'
        config['spring.cloud.gateway.server.webflux.httpclient.response-timeout'] = '120s'
    path = directory/(name + '.properties')
    path.write_text('\n'.join(str(key) + '=' + str(value) for key, value in config.items()) + '\n')
    path.chmod(0o600)
    return path


def stop_processes(state):
    for name, pid in state.get('processes', {}).items():
        args = run(['ps', '-p', str(pid), '-o', 'command='], required=False).stdout
        # 仅停止本脚本记录且命令中仍含演示配置/演示前端端口的进程，防止PID复用误伤。
        own_web = False
        if 'vue-cli-service' in args and '8092' in args:
            cwd = run(['lsof', '-a', '-p', str(pid), '-d', 'cwd', '-Fn'], required=False).stdout
            own_web = ('n' + str(ROOT/'admin-web') + '\n') in cwd
        if (state.get('stateDir', '\x00') in args and '.properties' in args) or own_web:
            try: os.kill(pid, signal.SIGTERM)
            except ProcessLookupError: pass


def start(state, directory):
    for name, port in PORTS.items():
        with socket.socket() as sock:
            if sock.connect_ex(('127.0.0.1', port)) == 0:
                raise RuntimeError(f'演示端口 {port} 已占用；不会停止不属于本演示的进程')
    processes = {}
    for name in ['auth', 'question', 'exam', 'report', 'gateway']:
        config = configuration(state, directory, name)
        log = (directory/(name + '.log')).open('a')
        process = subprocess.Popen(['java', '-Xms96m', '-Xmx320m', '-jar', str(ROOT/JARS[name]),
                                    '--spring.config.location=file:' + str(config)],
                                   cwd=ROOT, stdout=log, stderr=subprocess.STDOUT, start_new_session=True)
        processes[name] = process.pid
        log.close()
    env = dict(os.environ, SURVEY_API_TARGET='http://127.0.0.1:8290', VUE_APP_PERMISSION_DEMO='true')
    with (directory/'web.log').open('a') as log:
        process = subprocess.Popen(['node', str(ROOT/'admin-web/node_modules/@vue/cli-service/bin/vue-cli-service.js'),
                                    'serve', '--host', '127.0.0.1', '--port', '8092'],
                                   cwd=ROOT/'admin-web', env=env, stdout=log, stderr=subprocess.STDOUT,
                                   start_new_session=True)
        processes['web'] = process.pid
    state['processes'] = processes
    save(directory/'state.json', state)
    def ready():
        try:
            request = urllib.request.Request('http://127.0.0.1:8290/api/auth/login',
                data=b'{"username":"admin","password":"admin123"}', headers={'Content-Type': 'application/json'})
            result = json.load(urllib.request.urlopen(request, timeout=3))
            if result.get('code') != 0: return False
            headers = {'Authorization': 'Bearer ' + result['data']['token']}
            for path in ['/api/questionnaire/list', '/api/report/overview?questionnaireId=1']:
                probe = urllib.request.Request('http://127.0.0.1:8290' + path, headers=headers)
                if json.load(urllib.request.urlopen(probe, timeout=3)).get('code') != 0: return False
            return urllib.request.urlopen('http://127.0.0.1:8092', timeout=3).status == 200
        except Exception:
            return False
    wait_for(ready, '演示前端、网关、认证、题库、答卷和报表链路已就绪', 120)
    print('演示地址：http://127.0.0.1:8092/sys-user')
    print('仅演示账号：admin / demo_province / demo_city / demo_county / demo_school；初始演示密码均为 admin123')
    print('真实学生附件未导入；原有数据库、Redis、RabbitMQ、Nacos均未使用。')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('action', choices=['start', 'restart', 'stop'])
    parser.add_argument('--state-dir', required=True, type=Path)
    args = parser.parse_args()
    directory = args.state_dir.expanduser().resolve()
    if directory.is_relative_to(ROOT):
        raise SystemExit('演示密钥与状态目录必须位于仓库外')
    directory.mkdir(parents=True, exist_ok=True)
    directory.chmod(0o700)
    state_path = directory/'state.json'
    state = json.loads(state_path.read_text()) if state_path.exists() else {}
    state['stateDir'] = str(directory)
    if args.action == 'stop':
        stop_processes(state)
        for name in state.get('containers', {}).values():
            label = run(['docker', 'inspect', name, '--format', '{{index .Config.Labels "survey.permission-demo"}}'], required=False)
            if label.stdout.strip() == 'true': run(['docker', 'stop', name], required=False)
        print('已停止当前演示；容器和状态保留，不删除任何数据')
        return
    if not state.get('initialized'):
        if state.get('containers'):
            raise SystemExit('检测到未完成的初始化，请先检查专用演示容器，不会自动覆盖')
        initialize(state, directory)
    else:
        for name in state['containers'].values(): run(['docker', 'start', name])
        refresh_dependency_ports(state, directory)
        wait_dependencies(state)
    if args.action == 'restart':
        stop_processes(state)
        time.sleep(3)
    start(state, directory)


if __name__ == '__main__':
    main()
