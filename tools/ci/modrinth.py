#!/usr/bin/env python3
"""Modrinth release of Bettacraft (M74, .github/workflows/release.yml). Python 3 standard library only, no third-party action.

  python3 -I tools/ci/modrinth.py version --jar <jar> --changelog build/release-notes.md [--dry-run]
  python3 -I tools/ci/modrinth.py project --description build/modrinth/description.md [--dry-run]

version  uploads the jar of one release tag as a Modrinth version. The facts come from tools/ci/release_tag.sh (run here with
         the same environment as in release.yml: IS_TAG + GITHUB_REF_NAME for a pushed tag, INPUT_LOADER for a dry run), so
         the version number (the tag without its "v", e.g. 1.63.0-beta.1+neoforge-1.21.1), the channel (alpha / beta /
         release), the loader and the game versions (incl. Fabric 26.1-26.1.2) are the ones of the GitHub release and the
         CurseForge upload. The dependencies are the CurseForge ones of the branch (tools/ci/curseforge-<loader>.txt) mapped to
         Modrinth project ids by tools/ci/modrinth-projects.txt. A version number that already exists is not uploaded again:
         the same jar (SHA-1) is a notice, another jar fails.
project  keeps the project page in sync (once per release, on the NeoForge tag of master): the body (docs/description.md
         with pinned links, gradlew modrinthDescription), the fields of tools/ci/modrinth-project.json (links, licence,
         sides, categories), the AI disclosure Modrinth's content rules require, the icon and the gallery of
         docs/modrinth-gallery.json (new or changed images uploaded, metadata updated, images no longer listed deleted).
         Every step compares with the project first and writes only what differs.

--dry-run prints every request (the version JSON, the description length, the gallery plan) and sends no write request; with
a token it reads the project (GET only) to plan against the real state. Environment: MODRINTH_TOKEN (a personal access token
with the scopes PROJECT_READ, PROJECT_WRITE, VERSION_READ, VERSION_CREATE) and MODRINTH_PROJECT_ID (the project id, the slug
works too). tools/ci/test_modrinth.py tests the payloads offline.
"""
import argparse
import hashlib
import json
import os
import pathlib
import subprocess
import sys
import tempfile
import urllib.error
import urllib.parse
import urllib.request
import uuid

ROOT = pathlib.Path(__file__).resolve().parents[2]
API = 'https://api.modrinth.com/v2'
API_V3 = 'https://api.modrinth.com/v3'
USER_AGENT = '0verEngineer/BettaCraft release workflow (github.com/0verEngineer/BettaCraft)'
PROJECTS_FILE = ROOT / 'tools/ci/modrinth-projects.txt'
PROJECT_FILE = ROOT / 'tools/ci/modrinth-project.json'
GALLERY_FILE = ROOT / 'docs/modrinth-gallery.json'
IMAGES = ROOT / 'docs/images'
GALLERY_MAX_BYTES = 5 * 1024 * 1024  # "files of up to 5MiB" (POST /project/{id}/gallery)
ICON_MAX_BYTES = 256 * 1024  # "The new icon may be up to 256KiB in size" (PATCH /project/{id}/icon)
GALLERY_MAX_ITEMS = 64  # labrinth refuses more
BODY_MAX = 65536  # EditProject.body
VERSION_NUMBER_MAX = 32  # InitialVersionData.version_number
VERSION_NAME_MAX = 64
IMAGE_TYPES = {'.png': 'png', '.jpg': 'jpg', '.jpeg': 'jpeg', '.gif': 'gif'}
CONTENT_TYPES = {'png': 'image/png', 'jpg': 'image/jpeg', 'jpeg': 'image/jpeg', 'gif': 'image/gif'}


class Fail(Exception):
    pass


def notice(msg):
    print(f'::notice::{msg}')


# ---------------------------------------------------------------------------------------------------------- release facts

def release_facts(env=None, root=ROOT):
    """The outputs of tools/ci/release_tag.sh (the single source of the tag, versions and CurseForge dependencies), run in
    root (its gradle.properties and tools/ci/curseforge-<loader>.txt)."""
    env = dict(os.environ if env is None else env)
    with tempfile.TemporaryDirectory() as tmp:
        out = pathlib.Path(tmp) / 'out'
        out.write_text('')
        env['GITHUB_OUTPUT'] = str(out)
        r = subprocess.run(['bash', str(ROOT / 'tools/ci/release_tag.sh')], cwd=root, env=env, capture_output=True, text=True)
        if r.returncode != 0:
            raise Fail('tools/ci/release_tag.sh failed: ' + (r.stdout + r.stderr).strip())
        return parse_outputs(out.read_text(encoding='utf-8'))


def parse_outputs(text):
    """GITHUB_OUTPUT syntax: key=value and key<<EOF ... EOF blocks."""
    facts, lines, i = {}, text.splitlines(), 0
    while i < len(lines):
        line = lines[i]
        if '<<' in line and ('=' not in line or line.index('<<') < line.index('=')):
            key, mark = line.split('<<', 1)
            block = []
            i += 1
            while i < len(lines) and lines[i] != mark:
                block.append(lines[i])
                i += 1
            facts[key] = '\n'.join(block)
        elif '=' in line:
            key, value = line.split('=', 1)
            facts[key] = value
        i += 1
    return facts


def project_ids(path=PROJECTS_FILE):
    """CurseForge slug -> Modrinth project id (None: not on Modrinth)."""
    ids = {}
    for n, raw in enumerate(path.read_text(encoding='utf-8').splitlines(), 1):
        line = raw.split('#', 1)[0].strip()
        if not line:
            continue
        if '=' not in line:
            raise Fail(f'{path.name}:{n}: not <curseforge-slug>=<modrinth id>: {raw}')
        slug, pid = (s.strip() for s in line.split('=', 1))
        if slug in ids:
            raise Fail(f'{path.name}:{n}: {slug} twice')
        if pid != '-' and not (len(pid) == 8 and pid.isalnum()):
            raise Fail(f'{path.name}:{n}: {pid} is no Modrinth project id (8 letters and digits) or -')
        ids[slug] = None if pid == '-' else pid
    return ids


def dependencies(curseforge_lines, ids):
    """The CurseForge dependency lines slug(required|optional|embedded) as Modrinth dependencies, in their order (M85: embedded, a
    library inside our jar, is Modrinth's dependency type embedded too)."""
    deps = {}
    for raw in curseforge_lines.splitlines():
        line = raw.strip()
        if not line:
            continue
        if not (line.endswith('(required)') or line.endswith('(optional)') or line.endswith('(embedded)')):
            raise Fail(f'CurseForge dependency {line} is not slug(required), slug(optional) or slug(embedded)')
        slug, kind = line[:-1].split('(')
        if slug not in ids:
            raise Fail(f'CurseForge dependency {slug} has no line in {PROJECTS_FILE.relative_to(ROOT)} (its Modrinth id or -)')
        pid = ids[slug]
        if pid is None:
            continue
        if deps.get(pid) != 'required':
            deps[pid] = kind
    return [{'project_id': pid, 'dependency_type': kind} for pid, kind in deps.items()]


def version_payload(facts, ids, project_id):
    version_number = facts['tag'][1:] if facts['tag'].startswith('v') else facts['tag']
    expected = f"{facts['version']}+{facts['loader']}-{facts['mc']}"
    if version_number != expected:
        raise Fail(f'version number {version_number} is not {expected}')
    if len(version_number) > VERSION_NUMBER_MAX:
        raise Fail(f'version number {version_number} is longer than {VERSION_NUMBER_MAX} characters (Modrinth refuses it)')
    name = f"Bettacraft {facts['version']} ({facts['loader_name']} {facts['game_label']})"
    if len(name) > VERSION_NAME_MAX:
        raise Fail(f'version name {name} is longer than {VERSION_NAME_MAX} characters')
    if facts['type'] not in ('alpha', 'beta', 'release'):
        raise Fail(f"unknown channel {facts['type']}")
    games = [g for g in facts['game_versions'].splitlines() if g.strip()]
    return {
        'project_id': project_id,
        'name': name,
        'version_number': version_number,
        'version_type': facts['type'],
        'loaders': [facts['loader']],
        'game_versions': games,
        'dependencies': dependencies(facts.get('dependencies', ''), ids),
        'environment': 'client_and_server',
        'featured': False,
        'status': 'listed',
        'file_parts': ['jar'],
        'primary_file': 'jar',
    }


# --------------------------------------------------------------------------------------------------------------- the API

class Api:
    def __init__(self, token, dry_run):
        self.token = token
        self.dry_run = dry_run

    def request(self, method, url, body=None, content_type=None, write=False):
        """JSON (or None for 204 / 404 on GET). Write requests only outside a dry run."""
        if write and self.dry_run:
            size = '' if body is None else f' ({len(body)} bytes)'
            print(f'DRY RUN, not sent: {method} {url}{size}')
            return None
        headers = {'User-Agent': USER_AGENT, 'Accept': 'application/json'}
        if self.token:
            headers['Authorization'] = self.token
        if content_type:
            headers['Content-Type'] = content_type
        req = urllib.request.Request(url, data=body, method=method, headers=headers)
        try:
            with urllib.request.urlopen(req, timeout=120) as r:
                data = r.read()
        except urllib.error.HTTPError as e:
            text = e.read().decode('utf-8', 'replace')
            if method == 'GET' and e.code == 404:
                return None
            raise Fail(f'{method} {url}: HTTP {e.code} {text[:2000]}')
        return json.loads(data) if data.strip() else None

    def get(self, url):
        return self.request('GET', url)

    def json(self, method, url, payload):
        return self.request(method, url, json.dumps(payload).encode('utf-8'), 'application/json', write=True)

    def image(self, method, url, data, ext):
        return self.request(method, url, data, CONTENT_TYPES[ext], write=True)


def multipart(fields, files):
    """multipart/form-data: fields {name: text}, files [(name, filename, bytes, content type)]."""
    boundary = '----bettacraft' + uuid.uuid4().hex
    out = bytearray()
    for name, value in fields.items():
        out += f'--{boundary}\r\nContent-Disposition: form-data; name="{name}"\r\n'.encode()
        out += b'Content-Type: application/json\r\n\r\n' + value.encode('utf-8') + b'\r\n'
    for name, filename, data, ctype in files:
        out += f'--{boundary}\r\nContent-Disposition: form-data; name="{name}"; filename="{filename}"\r\n'.encode()
        out += f'Content-Type: {ctype}\r\n\r\n'.encode() + data + b'\r\n'
    out += f'--{boundary}--\r\n'.encode()
    return bytes(out), f'multipart/form-data; boundary={boundary}'


def sha1(data):
    return hashlib.sha1(data).hexdigest()


# --------------------------------------------------------------------------------------------------------------- version

def cmd_version(args):
    token = os.environ.get('MODRINTH_TOKEN', '')
    project = os.environ.get('MODRINTH_PROJECT_ID', '') or 'bettacraft'
    facts = release_facts()
    payload = version_payload(facts, project_ids(), project)
    changelog = pathlib.Path(args.changelog).read_text(encoding='utf-8')
    if len(changelog) > BODY_MAX:
        raise Fail(f'the changelog has {len(changelog)} characters, Modrinth takes at most {BODY_MAX}')
    payload['changelog'] = changelog
    jar = pathlib.Path(args.jar)
    data = jar.read_bytes() if jar.exists() else b''
    if not data and not args.dry_run:
        raise Fail(f'{jar} is missing')
    shown = dict(payload, changelog=f'<{len(changelog)} characters of {args.changelog}>')
    print('Modrinth version:')
    print(json.dumps(shown, indent=2))
    print(f'file: {jar.name} ({len(data)} bytes, SHA-1 {sha1(data) if data else "-"})')

    api = Api(token, args.dry_run)
    number = payload['version_number']
    existing = api.get(f'{API}/project/{urllib.parse.quote(project, safe="")}/version/{urllib.parse.quote(number, safe="")}') \
        if token or not args.dry_run else None
    if existing:
        hashes = [f.get('hashes', {}).get('sha1') for f in existing.get('files', [])]
        if data and sha1(data) in hashes:
            notice(f'Modrinth already has version {number} with this jar ({existing.get("id")}): nothing uploaded')
            return
        raise Fail(f'Modrinth already has version {number} ({existing.get("id")}) with another file (SHA-1 {hashes}): '
                   f'not uploaded again; delete it on Modrinth or release a new version')
    body, ctype = multipart({'data': json.dumps(payload)}, [('jar', jar.name, data, 'application/java-archive')])
    created = api.request('POST', f'{API}/version', body, ctype, write=True)
    if created:
        notice(f'Modrinth version {number} created: https://modrinth.com/mod/{project}/version/{created.get("id")}')


# --------------------------------------------------------------------------------------------------------------- project

def load_gallery(path=GALLERY_FILE, images=IMAGES):
    """The gallery manifest, checked: files in docs/images, types, sizes, unique titles and files, one featured image."""
    manifest = json.loads(path.read_text(encoding='utf-8'))
    items, problems, titles, files, digests = [], [], set(), set(), set()
    for order, e in enumerate(manifest['images']):
        f = images / e['file']
        ext = IMAGE_TYPES.get(f.suffix.lower())
        title, desc = e.get('title', '').strip(), e.get('description', '').strip()
        if ext is None:
            problems.append(f'{e["file"]}: not a png / jpg / gif (an animated WebP would become a still on Modrinth)')
        if not f.is_file():
            problems.append(f'{e["file"]}: not in docs/images')
            continue
        data = f.read_bytes()
        if len(data) > GALLERY_MAX_BYTES:
            problems.append(f'{e["file"]}: {len(data)} bytes, Modrinth takes at most {GALLERY_MAX_BYTES}')
        if not title or len(title) > 255:
            problems.append(f'{e["file"]}: a title of 1-255 characters is needed')
        if len(desc) > 2048:
            problems.append(f'{e["file"]}: description longer than 2048 characters')
        for seen, key, what in ((titles, title, 'title'), (files, e['file'], 'file'), (digests, sha1(data), 'image')):
            if key in seen:
                problems.append(f'{e["file"]}: the same {what} twice')
            seen.add(key)
        items.append({'file': e['file'], 'title': title, 'description': desc, 'featured': bool(e.get('featured', False)),
                      'ordering': order, 'ext': ext, 'sha1': sha1(data), 'size': len(data)})
    if sum(i['featured'] for i in items) > 1:
        problems.append('more than one featured image')
    if len(items) > GALLERY_MAX_ITEMS:
        problems.append(f'{len(items)} images, Modrinth takes at most {GALLERY_MAX_ITEMS}')
    if problems:
        raise Fail(f'{path.relative_to(ROOT)}: ' + '; '.join(problems))
    return items


def gallery_plan(wanted, current):
    """(delete urls, uploads, patches): what makes the project's gallery the manifest. Items match by title and image hash."""
    by_title = {}
    deletes = []
    for c in current:
        url = c.get('url', '')
        title = (c.get('title') or '').strip()
        match = next((w for w in wanted if w['title'] == title), None)
        if match is None or title in by_title or not (match['sha1'] in url or match['sha1'] in (c.get('raw_url') or '')):
            deletes.append(url)
        else:
            by_title[title] = c
    uploads, patches = [], []
    for w in wanted:
        c = by_title.get(w['title'])
        if c is None:
            uploads.append(w)
            continue
        change = {}
        if (c.get('description') or '') != w['description']:
            change['description'] = w['description']
        if c.get('ordering') != w['ordering']:
            change['ordering'] = w['ordering']
        if bool(c.get('featured')) != w['featured']:
            change['featured'] = w['featured']
        if change:
            patches.append((c['url'], w, change))
    return deletes, uploads, patches


def field_changes(fields, current, body):
    change = {}
    if (current.get('body') or '') != body:
        change['body'] = body
    for key, value in fields.items():
        if key == 'license_id':
            have = (current.get('license') or {}).get('id')
        elif key == 'license_url':
            have = (current.get('license') or {}).get('url')
        elif key in ('categories', 'additional_categories'):
            have = sorted(current.get(key) or [])
            value = sorted(value)
        else:
            have = current.get(key)
        if have != value:
            change[key] = fields[key]
    return change


def disclosure_change(wanted, current):
    """The PATCH /v3/project/{id}/disclosures body, or None when the disclosure is already set like this."""
    for d in (current or {}).get('disclosures', []):
        if d.get('type') == wanted['type'] and sorted(d.get('uses') or []) == sorted(wanted['uses']) \
                and (d.get('note') or '') == wanted['note']:
            return None
    return {'set': [{'type': wanted['type'], 'note': wanted['note'], 'uses': sorted(wanted['uses'])}], 'remove': []}


def cmd_project(args):
    token = os.environ.get('MODRINTH_TOKEN', '')
    project = os.environ.get('MODRINTH_PROJECT_ID', '') or 'bettacraft'
    pid = urllib.parse.quote(project, safe='')
    config = json.loads(PROJECT_FILE.read_text(encoding='utf-8'))
    body = pathlib.Path(args.description).read_text(encoding='utf-8')
    if len(body) > BODY_MAX:
        raise Fail(f'the description has {len(body)} characters, Modrinth takes at most {BODY_MAX}')
    wanted = load_gallery()
    icon = (ROOT / config['icon']).read_bytes()
    if len(icon) > ICON_MAX_BYTES:
        raise Fail(f'{config["icon"]}: {len(icon)} bytes, the Modrinth icon takes at most {ICON_MAX_BYTES}')

    api = Api(token, args.dry_run)
    current = api.get(f'{API}/project/{pid}') if token or not args.dry_run else None
    if current is None:
        if not args.dry_run:
            raise Fail(f'Modrinth project {project} not found (or the token cannot read it: PROJECT_READ)')
        print(f'(dry run without the project: planned against an empty project; {"no token" if not token else "not found"})')
        current = {}
    print(f'Modrinth project {project}: description {len(body)} characters, {len(wanted)} gallery images, '
          f'icon {config["icon"]} ({len(icon)} bytes)')

    change = field_changes(config['fields'], current, body)
    shown = {k: (f'<{len(v)} characters>' if k == 'body' else v) for k, v in change.items()}
    print('project fields to change: ' + (json.dumps(shown) if change else 'none'))
    if change:
        api.json('PATCH', f'{API}/project/{pid}', change)

    disc = disclosure_change(config['disclosure'], api.get(f'{API_V3}/project/{pid}/disclosures') if current else None)
    print('AI disclosure: ' + (json.dumps(disc) if disc else 'already set'))
    if disc:
        api.json('PATCH', f'{API_V3}/project/{pid}/disclosures', disc)

    icon_url = current.get('icon_url') or ''
    if sha1(icon) in icon_url:
        print('icon: unchanged')
    else:
        print(f'icon: upload {config["icon"]} (SHA-1 {sha1(icon)})')
        api.image('PATCH', f'{API}/project/{pid}/icon?ext=png', icon, 'png')

    deletes, uploads, patches = gallery_plan(wanted, current.get('gallery') or [])
    print(f'gallery: {len(deletes)} to delete, {len(uploads)} to upload, {len(patches)} to update, '
          f'{len(wanted) - len(uploads) - len(patches)} unchanged')
    for url in deletes:
        print(f'  delete {url}')
        api.request('DELETE', f'{API}/project/{pid}/gallery?' + urllib.parse.urlencode({'url': url}), write=True)
    # the featured image last: featuring one image clears the flag of the others
    for w in sorted(uploads, key=lambda w: w['featured']):
        print(f'  upload {w["ordering"]:2} {w["file"]} ({w["size"]} bytes) "{w["title"]}"{" featured" if w["featured"] else ""}')
        query = {'ext': w['ext'], 'featured': str(w['featured']).lower(), 'title': w['title'],
                 'description': w['description'], 'ordering': w['ordering']}
        api.image('POST', f'{API}/project/{pid}/gallery?' + urllib.parse.urlencode(query),
                  (IMAGES / w['file']).read_bytes(), w['ext'])
    for url, w, ch in sorted(patches, key=lambda p: p[2].get('featured', False)):
        print(f'  update "{w["title"]}": {json.dumps(ch)}')
        query = {'url': url, **{k: (str(v).lower() if isinstance(v, bool) else v) for k, v in ch.items()}}
        api.request('PATCH', f'{API}/project/{pid}/gallery?' + urllib.parse.urlencode(query), write=True)


def main(argv=None):
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = p.add_subparsers(dest='cmd', required=True)
    v = sub.add_parser('version', help='upload the jar of the release tag as a Modrinth version')
    v.add_argument('--jar', required=True)
    v.add_argument('--changelog', default='build/release-notes.md')
    v.add_argument('--dry-run', action='store_true')
    pr = sub.add_parser('project', help='sync description, fields, AI disclosure, icon and gallery')
    pr.add_argument('--description', default='build/modrinth/description.md')
    pr.add_argument('--dry-run', action='store_true')
    args = p.parse_args(argv)
    try:
        (cmd_version if args.cmd == 'version' else cmd_project)(args)
    except Fail as e:
        print(f'::error::{e}')
        return 1
    return 0


if __name__ == '__main__':
    sys.exit(main())
