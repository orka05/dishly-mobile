"""Validate the Dishly seed locally; --apply requires Google Application Default Credentials."""

import argparse
from io import BytesIO
from collections import Counter
import json
import os
from pathlib import Path
import xml.etree.ElementTree as ET


APP = Path(__file__).resolve().parents[1] / 'app'
DEMO_ID = 'dishly-demo-user'


def read_recipes():
    entries = ET.parse(APP / 'src/main/res/xml/home_recipes.xml').findall('recipe')
    recipes = {}
    for entry in entries:
        data = dict(entry.attrib)
        recipe_id = data.pop('id')
        if not recipe_id or '/' in recipe_id or recipe_id in recipes:
            raise ValueError(f'Invalid or duplicate recipe ID: {recipe_id}')
        for field in ('publishedAt', 'minutes', 'servings'):
            data[field] = int(data[field])
        data['ingredients'] = [dict(item.attrib) for item in entry.findall('ingredient')]
        data['steps'] = [dict(item.attrib) for item in entry.findall('step')]
        data['allergens'] = [item.attrib['name'] for item in entry.findall('allergen')]
        if not data['ingredients'] or not data['steps']:
            raise ValueError(f'Incomplete recipe: {recipe_id}')
        recipes[recipe_id] = data
    counts = Counter(item['author'] for item in recipes.values())
    if counts != {'user': 10, 'petar': 10}:
        raise ValueError(f'Unexpected author distribution: {counts}')
    return recipes


def seed_documents(recipes, petar_id, petar_name):
    if not petar_id or petar_id == DEMO_ID or petar_name.lower() != 'petar':
        raise ValueError('Invalid petar profile')
    documents = {
        'usernames/user': {'uid': DEMO_ID},
        f'profiles/{DEMO_ID}': {'username': 'user', 'bio': 'Dishly demo', 'location': '', 'recipeCount': 10},
        f'recipeAuthors/{DEMO_ID}': {'username': 'user'},
        f'recipeAuthors/{petar_id}': {'username': petar_name},
    }
    for recipe_id, recipe in recipes.items():
        uid = DEMO_ID if recipe['author'] == 'user' else petar_id
        documents[f'recipes/{recipe_id}'] = {
            **recipe, 'authorId': uid, 'author': documents[f'recipeAuthors/{uid}']['username']
        }
    return documents


def extras(recipes):
    from PIL import Image

    ratings = {}
    for item in ET.parse(APP / 'src/debug/res/values/home_ratings.xml').findall('string-array/item'):
        key, *votes = item.text.split(',')
        ratings[key] = [int(vote) for vote in votes]
        if key not in recipes or not all(1 <= vote <= 5 for vote in ratings[key]):
            raise ValueError(f'Invalid demo votes: {key}')
    result = {}
    for key, recipe in recipes.items():
        resource = recipe['photo'].split('/')[1]
        source, = (APP / 'src/main/res').glob(f'drawable*/{resource}.*')
        with Image.open(source) as image:
            image.thumbnail((960, 960), Image.Resampling.LANCZOS)
            output = BytesIO()
            image.convert('RGB').save(output, 'JPEG', quality=86, optimize=True)
        if output.tell() > 400000:
            raise ValueError(f'Oversized photo: {key}')
        result[key] = {'coverBytes': output.getvalue(), 'demoVotes': ratings.get(key, [])}
    print('Photos:', len(result), 'bytes:', sum(len(row['coverBytes']) for row in result.values()),
          'demo votes:', sum(map(len, ratings.values())))
    return result


def upload(project, recipes, additional=None):
    from google.cloud import firestore

    if project != 'dishly-5f70d' or os.getenv('FIRESTORE_EMULATOR_HOST'):
        raise ValueError('Expected the Dishly cloud project')
    database = firestore.Client(project=project)
    if additional is not None:
        batch = database.batch()
        for key, fields in additional.items():
            ref = database.document('recipes', key)
            snapshot = ref.get()
            data = snapshot.to_dict()
            if (not data or data.get('photo') != recipes[key]['photo'] or data.keys() & fields.keys()
                    or 'demoRatedAt' in data or data.get('author', '').lower() != recipes[key]['author']):
                raise ValueError(f'Unexpected or already migrated recipe: {key}')
            batch.update(ref, {**fields, 'demoRatedAt': firestore.SERVER_TIMESTAMP},
                         option=database.write_option(last_update_time=snapshot.update_time))
        batch.commit()
        for key, fields in additional.items():
            stored = database.document('recipes', key).get()
            if not stored.get('demoRatedAt') or any(stored.get(name) != value for name, value in fields.items()):
                raise RuntimeError(f'Verification failed: {key}')
        print('Verified all covers and demo ratings.')
        return

    @firestore.transactional
    def create(transaction):
        key = database.document('usernames/petar').get(transaction=transaction)
        if not key.exists:
            raise ValueError('Missing username: petar')
        uid = key.get('uid')
        profile = database.document('profiles', uid).get(transaction=transaction)
        if not profile.exists:
            raise ValueError('Missing profile: petar')
        documents = seed_documents(recipes, uid, profile.get('username'))
        for path, data in documents.items():
            transaction.create(database.document(path), data)
        return documents

    expected = create(database.transaction())
    stored = database.get_all([database.document(path) for path in expected])
    if {doc.reference.path: doc.to_dict() for doc in stored} != expected:
        raise RuntimeError('Import committed but verification failed')
    print('Verified demo profile and 20 Firestore recipes: petar 10, user 10.')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--apply', action='store_true')
    parser.add_argument('--extras', action='store_true')
    args = parser.parse_args()
    project_id = json.loads((APP / 'google-services.json').read_text(encoding='utf-8'))['project_info']['project_id']
    catalog = read_recipes()
    print(f'{project_id}: validated {len(catalog)} recipes (petar 10, user 10).')
    additional = extras(catalog) if args.extras else None
    if args.apply:
        upload(project_id, catalog, additional)