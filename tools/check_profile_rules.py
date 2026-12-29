from pathlib import Path

import google.auth
from google.auth.transport.requests import AuthorizedSession


def check_rules():
    source = (Path(__file__).resolve().parents[1] / 'firestore.rules').read_text(encoding='utf-8')
    cases = []
    labels = []

    def check(uid, method, path, allowed, data=None):
        request = {'method': method, 'path': '/databases/(default)/documents/' + path}
        if uid:
            request['auth'] = {'uid': uid, 'token': {'email_verified': True}}
        case = {'expectation': 'ALLOW' if allowed else 'DENY', 'request': request,
                'functionMocks': [{'function': 'exists', 'args': [{'anyValue': {}}],
                                   'result': {'value': True}}]}
        if data is not None:
            target = case if method == 'get' else request
            target['resource'] = {'data': data}
        cases.append(case)
        labels.append((uid, method, path, allowed))

    for uid in ('owner', 'visitor', None):
        own = uid == 'owner'
        check(uid, 'get', 'profiles/owner', bool(uid), {'username': 'petar'})
        check(uid, 'get', 'profiles/owner/favorites/pasta', own)
        check(uid, 'list', 'profiles/owner/favorites/pasta', own)
        check(uid, 'create', 'profiles/owner/favorites/pasta', own, {'recipeId': 'pasta'})
        check(uid, 'delete', 'profiles/owner/favorites/pasta', own)
        check(uid, 'get', 'profiles/owner/activity/pantry', own)
        check(uid, 'create', 'profiles/owner/activity/pantry', own, {'ids': ['rice']})
        for section in ('VIEWED', 'PREPARED'):
            path = f'profiles/owner/activity/{section}:pasta'
            check(uid, 'get', path, False)
            check(uid, 'create', path, False, {'time': 1000})
            check(uid, 'update', path, False, {'time': 2000})
        check(uid, 'list', 'recipes/pasta', bool(uid))
    check('owner', 'create', 'profiles/owner/favorites/pasta', False, {'recipeId': 'other'})
    check('visitor', 'get', 'profiles/owner', False, {'username': 'petar', 'email': 'private'})
    credentials, _ = google.auth.default(scopes=['https://www.googleapis.com/auth/cloud-platform'])
    response = AuthorizedSession(credentials).post(
        'https://firebaserules.googleapis.com/v1/projects/dishly-5f70d:test', timeout=45,
        json={'source': {'files': [{'name': 'firestore.rules', 'content': source}]},
              'testSuite': {'testCases': cases}})
    if not response.ok:
        raise RuntimeError(response.json()['error']['message'][:500])
    results = response.json()['testResults']
    failures = [label for label, result in zip(labels, results) if result['state'] != 'SUCCESS']
    if failures or len(results) != len(cases):
        raise RuntimeError(f'Unexpected rules results: {failures}')
    print(f'Passed {len(results)} Firestore rules checks.')


if __name__ == '__main__':
    check_rules()