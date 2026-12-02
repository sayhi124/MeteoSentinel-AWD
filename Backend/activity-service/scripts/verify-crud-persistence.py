"""Live CRUD verification with real isolated Qdrant and Activity processes (Windows)."""
import datetime
import json
import os
from pathlib import Path
import socket
import subprocess
import time
import urllib.error
import urllib.request
import uuid

ROOT = Path(__file__).resolve().parents[3]
MODULE = ROOT / 'Backend/activity-service'
RUN = ROOT / '.run' / ('activity-crud-' + datetime.datetime.now().strftime('%Y%m%d-%H%M%S'))
API = 'http://127.0.0.1:8226'
DB = 'http://127.0.0.1:6343'
COLLECTION = 'activity_catalog_v1'
PROCESSES = {}
CHECKS = []
NO_WINDOW = getattr(subprocess, 'CREATE_NO_WINDOW', 0)


def request(url, method='GET', body=None):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(url, data=data, method=method,
                                 headers={'Content-Type': 'application/json'})
    try:
        response = urllib.request.urlopen(req, timeout=75)
    except urllib.error.HTTPError as error:
        response = error
    with response:
        raw = response.read()
        try:
            result = json.loads(raw) if raw else None
        except ValueError:
            result = raw.decode(errors='replace')
        return response.status, result


def check(name, condition, evidence=None):
    if not condition:
        raise AssertionError(name + ': ' + str(evidence))
    CHECKS.append({'name': name, 'passed': True, 'evidence': evidence})
    print('PASS ' + name, flush=True)


def wait_for(url, seconds=90):
    deadline = time.monotonic() + seconds
    while time.monotonic() < deadline:
        try:
            if request(url)[0] == 200:
                return
        except (OSError, TimeoutError):
            pass
        time.sleep(1)
    raise RuntimeError('Not ready: ' + url)


def start(name, command):
    with (RUN / (name + '.log')).open('ab') as log:
        PROCESSES[name] = subprocess.Popen(command, cwd=RUN, stdout=log,
                                          stderr=subprocess.STDOUT, creationflags=NO_WINDOW)


def stop(name):
    process = PROCESSES.pop(name, None)
    if process is not None and process.poll() is None:
        subprocess.run(['taskkill', '/PID', str(process.pid), '/T', '/F'],
                       stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
                       creationflags=NO_WINDOW, check=True)
        process.wait(timeout=20)


def start_database():
    start('qdrant', [str(ROOT / '.tools/qdrant-runtime/qdrant.exe'),
                    '--config-path', str(RUN / 'qdrant.yaml')])
    wait_for(DB + '/readyz')


def start_activity():
    start('activity', ['java', '-Xms32m', '-Xmx192m', '-XX:ActiveProcessorCount=2',
          '-jar', str(MODULE / 'target/activity-service-1.0.0-SNAPSHOT.jar'),
          '--spring.profiles.active=discovery-lab', '--spring.config.import=',
          '--spring.cloud.config.enabled=false', '--eureka.client.enabled=false',
          '--spring.cloud.discovery.enabled=false', '--server.port=8226',
          '--eureka.instance.instance-id=activity-crud-verification',
          '--activity.messaging.enabled=false', '--activity.qdrant.url=' + DB])
    wait_for(API + '/actuator/health')


def point(identifier):
    return request(DB + '/collections/' + COLLECTION + '/points/' + identifier)


def run():
    for port in (8226, 6343, 6344):
        with socket.socket() as sock:
            if sock.connect_ex(('127.0.0.1', port)) == 0:
                raise RuntimeError('Port occupied; existing processes will not be stopped: ' + str(port))
    RUN.mkdir(parents=True)
    (RUN / 'qdrant.yaml').write_text('storage:\n  storage_path: ./storage\n  snapshots_path: ./snapshots\nservice:\n  host: 127.0.0.1\n  http_port: 6343\n  grpc_port: 6344\ntelemetry_disabled: true\n')
    report = {'startedAt': datetime.datetime.now(datetime.timezone.utc).isoformat(),
              'database': 'real Qdrant native process; isolated disk storage',
              'collection': COLLECTION, 'checks': CHECKS}
    try:
        start_database()
        report['qdrantVersion'] = request(DB)[1].get('version')
        start_activity()
        details = {'name': 'Persistence test cycling', 'description': 'Outdoor cycling test',
                   'category': 'CYCLE', 'durationMinutes': 60, 'minTemperatureC': 10,
                   'maxTemperatureC': 30, 'maxWindKmh': 20, 'maxRainMm': 1, 'tags': ['test']}
        status, created = request(API + '/api/activities', 'POST', details)
        check('CREATE returns 201', status == 201, {'status': status, 'response': created})
        identifier = created['id']
        status, stored = point(identifier)
        check('CREATE persisted exact payload in Qdrant', status == 200 and stored['result']['payload']['details'] == details)
        status, fetched = request(API + '/api/activities/' + identifier)
        check('READ one matches saved activity', status == 200 and fetched == created)
        status, listing = request(API + '/api/activities')
        check('LIST includes saved activity', status == 200 and any(a['id'] == identifier for a in listing['items']))
        status, other = request(API + '/api/activities', 'POST', {**details, 'name': 'Pagination test walk', 'category': 'WALK'})
        check('Second activity created', status == 201)
        status, page = request(API + '/api/activities?limit=1')
        status2, page2 = request(API + '/api/activities?limit=1&offset=' + str(page.get('nextOffset')))
        check('Pagination returns distinct records', status == status2 == 200 and len(page['items']) == len(page2['items']) == 1 and page['items'][0]['id'] != page2['items'][0]['id'])
        updated = {**details, 'name': 'Updated cycling', 'durationMinutes': 45, 'maxWindKmh': 15}
        status, changed = request(API + '/api/activities/' + identifier, 'PUT', updated)
        check('UPDATE returns 200 and preserves identity/creation date', status == 200 and changed['id'] == identifier and changed['createdAt'] == created['createdAt'])
        check('UPDATE persisted exact payload in Qdrant', point(identifier)[1]['result']['payload']['details'] == updated)
        stop('activity')
        start_activity()
        check('Saved update survives Activity restart', request(API + '/api/activities/' + identifier)[1] == changed)
        stop('activity')
        stop('qdrant')
        start_database()
        start_activity()
        check('Saved update survives Qdrant and Activity restart', request(API + '/api/activities/' + identifier)[1] == changed)
        for label, bad in [('Missing required attributes', {'name': 'Incomplete'}),
                           ('Invalid temperature range', {**details, 'minTemperatureC': 40}),
                           ('Invalid duration', {**details, 'durationMinutes': 0})]:
            status, body = request(API + '/api/activities', 'POST', bad)
            check(label + ' rejected with 400', status == 400, {'status': status})
        check('Invalid list limit rejected with 400', request(API + '/api/activities?limit=0')[0] == 400)
        missing = str(uuid.uuid4())
        for method, body in [('GET', None), ('PUT', details), ('DELETE', None)]:
            check(method + ' nonexistent activity returns 404', request(API + '/api/activities/' + missing, method, body)[0] == 404)
        check('DELETE returns 204', request(API + '/api/activities/' + identifier, 'DELETE')[0] == 204)
        check('DELETE removes Qdrant point', point(identifier)[0] == 404)
        check('Deleted activity returns 404', request(API + '/api/activities/' + identifier)[0] == 404)
        stop('activity')
        stop('qdrant')
        start_database()
        start_activity()
        check('Deletion survives Qdrant and Activity restart', request(API + '/api/activities/' + identifier)[0] == 404)
        request(API + '/api/activities/' + other['id'], 'DELETE')
        check('List empty after deleting test records', request(API + '/api/activities')[1]['items'] == [])
        stop('qdrant')
        check('Database outage returns 503 rather than false success', request(API + '/api/activities', 'POST', details)[0] == 503)
        report['passed'] = True
    except Exception as error:
        report['passed'] = False
        report['failure'] = str(error)
        raise
    finally:
        for name in list(PROCESSES):
            stop(name)
        report['finishedAt'] = datetime.datetime.now(datetime.timezone.utc).isoformat()
        (RUN / 'report.json').write_text(json.dumps(report, indent=2), encoding='utf-8')
        print('Report: ' + str(RUN / 'report.json'), flush=True)


if __name__ == '__main__':
    run()
