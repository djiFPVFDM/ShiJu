#!/usr/bin/env python3
"""Rebuild ShiJu's bundled corpus from its pinned, unmodified source ZIP.

Run: python licenses/build_quote_database.py
The first run downloads the pinned upstream snapshot if it is absent.
Later runs use licenses/hitokoto-source.zip without network access.
"""
from __future__ import annotations
import concurrent.futures
import hashlib
import io
import json
import re
import sqlite3
import sys
import time
import urllib.request
import zipfile
from collections import Counter
from pathlib import Path

COMMIT = 'aea215a356facb7b936b74727538533bb52b0836'
SOURCE = 'https://github.com/hitokoto-osc/sentences-bundle'
ROOT = Path(__file__).resolve().parents[1]
LICENSES = ROOT / 'licenses'
ARCHIVE = LICENSES / 'hitokoto-source.zip'
TARGET = ROOT / 'app/src/main/assets/quotes.db'
KEYS = tuple('abcdefghijkl')
PATHS = ('LICENSE', 'README.md', 'categories.json', 'version.json') + tuple('sentences/' + k + '.json' for k in KEYS)
BLOCKLIST = ('傻逼', '傻屄', '煞笔', '操你妈', '日你妈', '妈逼', '鸡巴', '你妈的', '他妈的', '狗日的', '傻B', '傻b', '微信号', '加微信', '代开发票', '约炮', '裸聊', '博彩', '包养')

def sha256(data):
    return hashlib.sha256(data).hexdigest()

def download(path):
    url = 'https://raw.githubusercontent.com/hitokoto-osc/sentences-bundle/' + COMMIT + '/' + path
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers={'User-Agent': 'ShiJu-reproducible-corpus-builder/1.0'})
            with urllib.request.urlopen(req, timeout=60) as response:
                return path, response.read()
        except Exception:
            if attempt == 3:
                raise
            time.sleep(attempt + 1)

def load_source():
    if not ARCHIVE.exists():
        with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
            parts = dict(pool.map(download, PATHS))
        with zipfile.ZipFile(ARCHIVE, 'w', compression=zipfile.ZIP_DEFLATED, compresslevel=9) as output:
            for path in PATHS:
                info = zipfile.ZipInfo(path, date_time=(2026, 11, 26, 0, 0, 0))
                info.compress_type = zipfile.ZIP_DEFLATED
                output.writestr(info, parts[path])
    with zipfile.ZipFile(ARCHIVE) as source:
        return {path: source.read(path) for path in PATHS}

def clean(value):
    return re.sub(r'\s+', ' ', str(value or '')).strip()

def main():
    LICENSES.mkdir(parents=True, exist_ok=True)
    parts = load_source()
    (LICENSES / 'AGPL-3.0.txt').write_bytes(parts['LICENSE'])
    (LICENSES / 'UPSTREAM_README.md').write_bytes(parts['README.md'])
    categories = json.loads(parts['categories.json'])
    version = json.loads(parts['version.json'])['bundle_version']
    counts = Counter()
    excluded = Counter()
    seen = set()
    selected = []
    provenance = []
    upstream_count = 0
    for key in KEYS:
        for item in json.loads(parts['sentences/' + key + '.json']):
            upstream_count += 1
            quote = clean(item.get('hitokoto'))
            if not 5 <= len(quote) <= 180:
                excluded['length'] += 1
                continue
            if any(ord(c) < 32 for c in quote) or '\ufffd' in quote:
                excluded['invalid_character'] += 1
                continue
            if re.search(r'https?://|www\.|\b[\w.-]+\.(?:com|cn|net|org)\b', quote, re.I):
                excluded['url'] += 1
                continue
            if any(word in quote for word in BLOCKLIST):
                excluded['basic_content_filter'] += 1
                continue
            fingerprint = re.sub(r'[\s，。！？、；：,.!?;:“”‘’\"\'…—-]', '', quote).casefold()
            if fingerprint in seen:
                excluded['duplicate'] += 1
                continue
            seen.add(fingerprint)
            quote_id = len(selected) + 1
            selected.append((quote_id, quote, clean(item.get('from')), clean(item.get('from_who')), key))
            provenance.append((quote_id, str(item.get('id', '')), clean(item.get('uuid'))))
            counts[key] += 1
    assert len(selected) >= 10000, 'Corpus unexpectedly small; inspect upstream data.'
    TARGET.parent.mkdir(parents=True, exist_ok=True)
    if TARGET.exists():
        TARGET.unlink()
    con = sqlite3.connect(TARGET)
    con.execute('PRAGMA page_size=4096')
    con.execute('PRAGMA encoding="UTF-8"')
    con.execute('PRAGMA journal_mode=DELETE')
    con.execute('PRAGMA user_version=1')
    con.executescript('''
        CREATE TABLE quotes (id INTEGER PRIMARY KEY, text TEXT NOT NULL, source TEXT NOT NULL, author TEXT NOT NULL, category TEXT NOT NULL);
        CREATE INDEX quotes_category_id ON quotes(category,id);
        CREATE TABLE provenance (quote_id INTEGER PRIMARY KEY, upstream_id TEXT NOT NULL, upstream_uuid TEXT NOT NULL);
        CREATE TABLE meta (key TEXT PRIMARY KEY,value TEXT NOT NULL);
    ''')
    con.executemany('INSERT INTO quotes VALUES (?,?,?,?,?)', selected)
    con.executemany('INSERT INTO provenance VALUES (?,?,?)', provenance)
    metadata = {
        'count': str(len(selected)),
        'version': version + '-' + COMMIT[:12],
        'source': SOURCE,
        'license': 'AGPL-3.0',
        'commit': COMMIT,
        'source_archive_sha256': sha256(ARCHIVE.read_bytes()),
        'categories': json.dumps({c['key']: c['name'] for c in categories}, ensure_ascii=False),
        'category_counts': json.dumps(dict(counts), sort_keys=True),
        'filter_version': '1',
        'build_date': '2026-11-26',
    }
    con.executemany('INSERT INTO meta VALUES (?,?)', sorted(metadata.items()))
    con.commit()
    con.execute('VACUUM')
    assert con.execute('PRAGMA integrity_check').fetchone() == ('ok',)
    assert con.execute('SELECT min(id),max(id),count(*) FROM quotes').fetchone() == (1,len(selected),len(selected))
    assert con.execute('SELECT count(*) FROM quotes WHERE text IS NULL OR category NOT IN ("a","b","c","d","e","f","g","h","i","j","k","l")').fetchone()[0] == 0
    assert con.execute('SELECT count(*) FROM provenance').fetchone()[0] == len(selected)
    con.close()
    report = {
        'commit': COMMIT, 'bundle_version': version, 'upstream_count': upstream_count,
        'included_count': len(selected), 'excluded': dict(excluded), 'category_counts': dict(counts),
        'database_bytes': TARGET.stat().st_size, 'database_sha256': sha256(TARGET.read_bytes()),
        'source_archive_sha256': metadata['source_archive_sha256'],
        'upstream_file_sha256': {p:sha256(parts[p]) for p in PATHS},
        'checks': ['SQLite integrity_check=ok','IDs consecutive from 1','No null required fields','All twelve categories valid','Every included quote has preserved upstream provenance']
    }
    (LICENSES / 'corpus-manifest.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')
    print(json.dumps(report,ensure_ascii=True,indent=2))

if __name__ == '__main__':
    main()
