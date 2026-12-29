"""Check the shared list and keep the library manifest in step with it.

  python tools/check.py           check only (CI)
  python tools/check.py --write   also rewrite the manifest
"""
import json, re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / 'library/src/main'
NAME = re.compile(r'[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+')
SYSTEM = ('android.', 'com.android.', 'com.google.android.')   # a listed system app would match every phone
# Say what was observed, do not call anybody names.
WORDS = ('小偷', '盗贼', '骗子', '垃圾', 'thief', 'thieves', 'scammer', 'stolen by')


def problems(data):
    bad, seen = [], set()
    if set(data) != {'version', 'apps'} or data['version'] != 1 or not isinstance(data['apps'], list):
        return ['the list must be {"version": 1, "apps": [...]}']
    for i, app in enumerate(data['apps'], 1):
        if not isinstance(app, dict) or not {'package', 'text'} <= set(app) <= {'package', 'text', 'text_en'}:
            bad.append(f'entry {i}: needs package and text, may have text_en, nothing else'); continue
        if not all(isinstance(v, str) and v.strip() == v and v for v in app.values()):
            bad.append(f'entry {i}: every value must be non-empty text without spaces around it'); continue
        name = app['package']
        if not NAME.fullmatch(name): bad.append(f'{name}: not a package name')
        if (name + '.').startswith(SYSTEM): bad.append(f'{name}: system apps cannot be listed')
        if name in seen: bad.append(f'{name}: listed twice')
        seen.add(name)
        for key in ('text', 'text_en'):
            text = app.get(key, '')
            if len(text) > 200: bad.append(f'{name}: {key} is longer than 200 characters')
            bad += [f'{name}: {key} says "{w}", describe the facts instead' for w in WORDS if w in text.lower()]
    names = [a.get('package', '') for a in data['apps'] if isinstance(a, dict)]
    if names != sorted(names): bad.append('sort the entries by package name')
    return bad


def manifest(data):
    apps = ''.join(f'        <package android:name="{a["package"]}" />\n' for a in data['apps'])
    queries = f'    <queries>\n{apps}    </queries>\n' if apps else ''
    return ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Written by tools/check.py from the list. Do not edit. -->\n'
            '<manifest xmlns:android="http://schemas.android.com/apk/res/android">\n'
            '    <!-- Lets the calling app open the system uninstall window for itself. -->\n'
            '    <uses-permission android:name="android.permission.REQUEST_DELETE_PACKAGES" />\n'
            f'{queries}</manifest>\n')


def main():
    data = json.loads((MAIN / 'assets/origin-check/list.json').read_text(encoding='utf-8'))
    bad = problems(data)
    if not bad:
        path = MAIN / 'AndroidManifest.xml'
        if '--write' in sys.argv: path.write_text(manifest(data), encoding='utf-8', newline='\n')
        elif not path.exists() or path.read_text(encoding='utf-8') != manifest(data): bad.append('run: python tools/check.py --write')
    if bad: sys.exit('\n'.join(bad))
    print(f'ok, {len(data["apps"])} apps')


if __name__ == '__main__': main()
