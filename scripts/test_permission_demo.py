"""演示启停脚本回归测试，不启动容器、不连接业务服务。"""
import json
from pathlib import Path
from types import SimpleNamespace
import sys
import unittest
from unittest.mock import patch

sys.dont_write_bytecode = True
import permission_demo as demo


class DependencyPortTest(unittest.TestCase):
    def test_refresh_replaces_all_previous_ports_and_persists_them(self):
        state = {'containers': {'mysql': 'demo-mysql', 'redis': 'demo-redis', 'rabbit': 'demo-rabbit'},
                 'mysqlPort': 10001, 'redisPort': 10002, 'rabbitPort': 10003}
        ports = {'demo-mysql': 20001, 'demo-redis': 20002, 'demo-rabbit': 20003}
        with patch.object(demo, 'run', side_effect=lambda args: SimpleNamespace(
                stdout=f'127.0.0.1:{ports[args[2]]}\n')) as run, patch.object(demo, 'save') as save:
            demo.refresh_dependency_ports(state, Path('/demo-state'))
        self.assertEqual([state[name + 'Port'] for name in ['mysql', 'redis', 'rabbit']],
                         [20001, 20002, 20003])
        self.assertEqual(run.call_count, 3)
        save.assert_called_once_with(Path('/demo-state/state.json'), state)

    def test_existing_start_refreshes_ports_and_waits_before_starting_apps(self):
        state = {'initialized': True, 'containers': {'mysql': 'demo-mysql'}}
        events = []
        with patch.object(sys, 'argv', ['permission_demo.py', 'start', '--state-dir', '/demo-state']), \
                patch.object(Path, 'mkdir'), patch.object(Path, 'chmod'), \
                patch.object(Path, 'exists', return_value=True), \
                patch.object(Path, 'read_text', return_value=json.dumps(state)), \
                patch.object(demo, 'run'), \
                patch.object(demo, 'refresh_dependency_ports', side_effect=lambda *_: events.append('ports')), \
                patch.object(demo, 'wait_dependencies', side_effect=lambda *_: events.append('ready')), \
                patch.object(demo, 'start', side_effect=lambda *_: events.append('apps')):
            demo.main()
        self.assertEqual(events, ['ports', 'ready', 'apps'])


if __name__ == '__main__':
    unittest.main()
