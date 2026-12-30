#!/usr/bin/env python3
"""Offline tests of the Modrinth release (M74, tools/ci/modrinth.py): no request leaves the machine.

  python3 -I tools/ci/test_modrinth.py        (build.yml runs it after curseforgeDescription; locally: py -I tools/ci/test_modrinth.py)

The version payload of both loaders of this branch (game versions as the CurseForge upload, incl. widened Fabric ranges,
channel, loader, dependencies by Modrinth id), the channel of every pre-release suffix (release_tag.sh in a scratch copy),
every CurseForge dependency slug of the branch mapped to a Modrinth id or marked as missing, the gallery manifest (files in
docs/images, types, the 5 MiB limit), the gallery and project sync plans, the AI disclosure, the pinned description
(build/modrinth/description.md when it was built; REQUIRE_DESCRIPTION=1 makes it mandatory) and both dry runs end to end.
"""
import contextlib
import io
import json
import os
import pathlib
import re
import shutil
import sys
import tempfile
import unittest

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import modrinth  # noqa: E402

ROOT = modrinth.ROOT


def prop(name, root=ROOT):
    for line in (root / 'gradle.properties').read_text(encoding='utf-8').splitlines():
        if line.startswith(name + '='):
            return line.split('=', 1)[1].strip()
    return None


def dry_env(loader):
    env = {k: v for k, v in os.environ.items() if not k.startswith(('MODRINTH_', 'GITHUB_'))}
    env.update(IS_TAG='false', INPUT_LOADER=loader)
    return env


class VersionPayload(unittest.TestCase):
    def payload(self, loader):
        facts = modrinth.release_facts(dry_env(loader))
        return facts, modrinth.version_payload(facts, modrinth.project_ids(), 'AABBCCDD')

    def test_both_loaders_of_this_branch(self):
        mc, version = prop('minecraft_version'), prop('mod_version')
        fabric_games = [g.strip() for g in prop('fabric_game_versions').split(',') if g.strip()]
        for loader, games in (('neoforge', [mc]), ('fabric', fabric_games)):
            with self.subTest(loader=loader):
                facts, p = self.payload(loader)
                self.assertEqual(f'{version}+{loader}-{mc}', p['version_number'])
                self.assertLessEqual(len(p['version_number']), modrinth.VERSION_NUMBER_MAX)
                self.assertEqual([loader], p['loaders'])
                # the same list as the CurseForge upload (release_tag.sh game_versions)
                self.assertEqual(games, p['game_versions'])
                self.assertEqual(facts['game_versions'].splitlines(), p['game_versions'])
                self.assertIn(mc, p['game_versions'])
                label = games[0] if len(games) == 1 else f'{games[0]}-{games[-1]}'
                self.assertEqual(f"Bettacraft {version} ({'NeoForge' if loader == 'neoforge' else 'Fabric'} {label})", p['name'])
                self.assertEqual(p['primary_file'], 'jar')
                self.assertEqual(p['file_parts'], ['jar'])
                self.assertEqual('client_and_server', p['environment'])
                self.assertIn(p['version_type'], ('alpha', 'beta', 'release'))
                # the project page is synced by one tag per release: the NeoForge tag of master
                self.assertEqual(str(loader == 'neoforge' and prop('release_make_latest') == 'true').lower(), facts['modrinth_sync'])
                ids = {d['project_id'] for d in p['dependencies']}
                self.assertEqual(len(ids), len(p['dependencies']), 'no project twice')
                for d in p['dependencies']:
                    self.assertRegex(d['project_id'], r'^[A-Za-z0-9]{8}$')
                    self.assertIn(d['dependency_type'], ('required', 'optional', 'embedded'))  # M85: GuideME is embedded
                required = {d['project_id'] for d in p['dependencies'] if d['dependency_type'] == 'required'}
                if loader == 'fabric':
                    # Fabric API and Forge Config API Port, as on CurseForge
                    self.assertEqual({'P7dR8mSH', 'ohNO6lps'}, required)
                else:
                    self.assertEqual(set(), required)

    def test_every_curseforge_slug_is_mapped(self):
        ids = modrinth.project_ids()
        for loader in ('neoforge', 'fabric'):
            for line in (ROOT / f'tools/ci/curseforge-{loader}.txt').read_text(encoding='utf-8').splitlines():
                line = line.strip()
                if line and not line.startswith('#'):
                    slug = line.split('(')[0]
                    self.assertIn(slug, ids, f'{slug} of curseforge-{loader}.txt has no line in modrinth-projects.txt')

    def test_dependency_mapping(self):
        ids = {'a': 'AAAAAAAA', 'b': None, 'c': 'CCCCCCCC', 'c2': 'CCCCCCCC'}
        deps = modrinth.dependencies('a(required)\nb(optional)\nc(optional)\nc2(required)\n', ids)
        self.assertEqual([{'project_id': 'AAAAAAAA', 'dependency_type': 'required'},
                          {'project_id': 'CCCCCCCC', 'dependency_type': 'required'}], deps)
        with self.assertRaises(modrinth.Fail):
            modrinth.dependencies('unknown(optional)', ids)
        with self.assertRaises(modrinth.Fail):
            modrinth.dependencies('a', ids)
        # M85: an embedded library (jar in jar) keeps its type; one that is not on Modrinth is left out
        deps = modrinth.dependencies('c(embedded)' + chr(10) + 'b(embedded)' + chr(10), ids)
        self.assertEqual([{'project_id': 'CCCCCCCC', 'dependency_type': 'embedded'}], deps)
        with self.assertRaises(modrinth.Fail):
            modrinth.dependencies('a(bundled)', ids)

    def test_channel_from_the_version(self):
        # release_tag.sh in a scratch copy of the branch facts, with a pushed tag of each kind
        for version, channel in (('2.0.0', 'release'), ('2.0.0-beta.3', 'beta'), ('2.0.0-rc.1', 'beta'), ('2.0.0-alpha.1', 'alpha')):
            with self.subTest(version=version), tempfile.TemporaryDirectory() as tmp:
                root = pathlib.Path(tmp)
                (root / 'tools/ci').mkdir(parents=True)
                for loader in ('neoforge', 'fabric'):
                    shutil.copy(ROOT / f'tools/ci/curseforge-{loader}.txt', root / 'tools/ci')
                text = (ROOT / 'gradle.properties').read_text(encoding='utf-8')
                text = re.sub(r'(?m)^mod_version=.*$', f'mod_version={version}', text)
                (root / 'gradle.properties').write_text(text, encoding='utf-8')
                mc = prop('minecraft_version')
                env = dry_env('neoforge')
                env.update(IS_TAG='true', GITHUB_REF_NAME=f'v{version}+fabric-{mc}')
                facts = modrinth.release_facts(env, root)
                p = modrinth.version_payload(facts, modrinth.project_ids(), 'AABBCCDD')
                self.assertEqual(channel, p['version_type'])
                self.assertEqual(f'{version}+fabric-{mc}', p['version_number'])
                self.assertEqual(['fabric'], p['loaders'])

    def test_release_branch_and_branch_check(self):
        # M76: a tag publishes only a commit of the release branch of its Minecraft version (CHECK_BRANCH=true in release.yml)
        import subprocess
        mc, version = prop('minecraft_version'), prop('mod_version')
        branch = 'master' if prop('release_make_latest') == 'true' else mc
        with tempfile.TemporaryDirectory() as tmp:
            root = pathlib.Path(tmp)
            (root / 'tools/ci').mkdir(parents=True)
            for loader in ('neoforge', 'fabric'):
                shutil.copy(ROOT / f'tools/ci/curseforge-{loader}.txt', root / 'tools/ci')
            shutil.copy(ROOT / 'gradle.properties', root / 'gradle.properties')

            def git(*args):
                return subprocess.run(['git', '-c', 'user.name=t', '-c', 'user.email=t@t', '-c', 'commit.gpgsign=false', *args],
                                      cwd=root, check=True, capture_output=True, text=True).stdout.strip()
            git('init', '-q')
            git('add', '.')
            git('commit', '-qm', 'on the branch')
            on_branch = git('rev-parse', 'HEAD')
            git('update-ref', f'refs/remotes/origin/{branch}', on_branch)
            git('commit', '-q', '--allow-empty', '-m', 'unmerged')
            unmerged = git('rev-parse', 'HEAD')
            env = dry_env('neoforge')
            env.update(IS_TAG='true', GITHUB_REF_NAME=f'v{version}+neoforge-{mc}')
            self.assertEqual(branch, modrinth.release_facts(env, root)['branch'])
            env.update(CHECK_BRANCH='true', GITHUB_SHA=on_branch)
            self.assertEqual(branch, modrinth.release_facts(env, root)['branch'])
            env.update(GITHUB_SHA=unmerged)
            with self.assertRaisesRegex(modrinth.Fail, f'is not on origin/{re.escape(branch)}'):
                modrinth.release_facts(env, root)
            git('update-ref', '-d', f'refs/remotes/origin/{branch}')
            env.update(GITHUB_SHA=on_branch)
            with self.assertRaisesRegex(modrinth.Fail, 'is not fetched'):
                modrinth.release_facts(env, root)

    def test_longest_version_number_fits(self):
        mc = prop('minecraft_version')
        self.assertLessEqual(len(f'{prop("mod_version").split("-")[0]}-beta.99+neoforge-{mc}'), modrinth.VERSION_NUMBER_MAX)

    def test_outputs_parser(self):
        facts = modrinth.parse_outputs('a=1\nb<<EOF\nx\ny\nEOF\nc=d=e\n')
        self.assertEqual({'a': '1', 'b': 'x\ny', 'c': 'd=e'}, facts)

    def test_multipart(self):
        body, ctype = modrinth.multipart({'data': '{"x":1}'}, [('jar', 'a.jar', b'PK\x03\x04', 'application/java-archive')])
        boundary = ctype.split('boundary=')[1]
        self.assertTrue(body.startswith(f'--{boundary}\r\n'.encode()))
        self.assertIn(b'name="data"', body)
        self.assertIn(b'name="jar"; filename="a.jar"', body)
        self.assertTrue(body.endswith(f'--{boundary}--\r\n'.encode()))


class Gallery(unittest.TestCase):
    def test_manifest(self):
        items = modrinth.load_gallery()
        self.assertGreaterEqual(len(items), 10)
        self.assertEqual(1, sum(i['featured'] for i in items))
        for i in items:
            f = ROOT / 'docs/images' / i['file']
            self.assertTrue(f.is_file(), i['file'])
            self.assertLessEqual(f.stat().st_size, modrinth.GALLERY_MAX_BYTES, i['file'])
            self.assertIn(f.suffix, ('.jpg', '.png', '.gif'), i['file'])
            self.assertTrue(i['title'] and i['description'], i['file'])

    def test_manifest_problems_are_found(self):
        with tempfile.TemporaryDirectory() as tmp:
            d = pathlib.Path(tmp)
            (d / 'a.jpg').write_bytes(b'a')
            (d / 'b.webp').write_bytes(b'b')
            (d / 'big.png').write_bytes(b'0' * (modrinth.GALLERY_MAX_BYTES + 1))
            m = d / 'm.json'
            m.write_text(json.dumps({'images': [
                {'file': 'a.jpg', 'title': 'A', 'description': '', 'featured': True},
                {'file': 'a.jpg', 'title': 'A', 'description': '', 'featured': True},
                {'file': 'b.webp', 'title': 'B'}, {'file': 'missing.jpg', 'title': 'M'}, {'file': 'big.png', 'title': 'Big'}]}))
            old_root = modrinth.ROOT
            modrinth.ROOT = d
            try:
                with self.assertRaises(modrinth.Fail) as e:
                    modrinth.load_gallery(m, d)
            finally:
                modrinth.ROOT = old_root
            msg = str(e.exception)
            for part in ('the same title twice', 'the same file twice', 'not a png / jpg / gif', 'not in docs/images',
                         'Modrinth takes at most', 'more than one featured'):
                self.assertIn(part, msg)

    def wanted(self):
        return [{'title': 'A', 'description': 'a', 'featured': True, 'ordering': 0, 'sha1': '1' * 40, 'file': 'a.jpg'},
                {'title': 'B', 'description': 'b', 'featured': False, 'ordering': 1, 'sha1': '2' * 40, 'file': 'b.gif'}]

    def test_plan_empty_project(self):
        deletes, uploads, patches = modrinth.gallery_plan(self.wanted(), [])
        self.assertEqual(([], ['A', 'B'], []), (deletes, [u['title'] for u in uploads], patches))

    def test_plan_in_sync(self):
        current = [{'url': f'https://cdn/x/{"1" * 40}_350.webp', 'raw_url': f'https://cdn/x/{"1" * 40}.jpg', 'title': 'A',
                    'description': 'a', 'featured': True, 'ordering': 0},
                   {'url': f'https://cdn/x/{"2" * 40}.gif', 'title': 'B', 'description': 'b', 'featured': False, 'ordering': 1}]
        self.assertEqual(([], [], []), modrinth.gallery_plan(self.wanted(), current))

    def test_plan_changes(self):
        current = [{'url': 'https://cdn/x/old_350.webp', 'raw_url': 'https://cdn/x/old.jpg', 'title': 'A', 'featured': True},
                   {'url': f'https://cdn/x/{"2" * 40}.gif', 'title': 'B', 'description': 'old', 'featured': True, 'ordering': 5},
                   {'url': 'https://cdn/x/gone.png', 'title': 'Gone', 'featured': False},
                   {'url': f'https://cdn/x/{"2" * 40}_dup.gif', 'title': 'B', 'featured': False}]
        deletes, uploads, patches = modrinth.gallery_plan(self.wanted(), current)
        self.assertEqual(['https://cdn/x/old_350.webp', 'https://cdn/x/gone.png', f'https://cdn/x/{"2" * 40}_dup.gif'], deletes)
        self.assertEqual(['A'], [u['title'] for u in uploads])
        self.assertEqual([(f'https://cdn/x/{"2" * 40}.gif', {'description': 'b', 'ordering': 1, 'featured': False})],
                         [(u, c) for u, _, c in patches])


class Project(unittest.TestCase):
    def test_project_config(self):
        config = json.loads(modrinth.PROJECT_FILE.read_text(encoding='utf-8'))
        icon = ROOT / config['icon']
        self.assertTrue(icon.is_file())
        self.assertLessEqual(icon.stat().st_size, modrinth.ICON_MAX_BYTES)
        self.assertEqual(b'\x89PNG', icon.read_bytes()[:4])
        f = config['fields']
        self.assertEqual('MIT', f['license_id'])
        self.assertLessEqual(len(f['categories']), 3)
        self.assertEqual(('required', 'required'), (f['client_side'], f['server_side']))
        d = config['disclosure']
        self.assertEqual('ai_content', d['type'])
        self.assertTrue(d['uses'] and set(d['uses']) <= {'code', 'assets', 'text'})
        self.assertIn('code', d['uses'])
        # the transparency text of the mod page stays (Modrinth content rules section 6)
        desc = (ROOT / 'docs/description.md').read_text(encoding='utf-8')
        self.assertIn('AI disclosure: developed with the help of AI coding tools.', desc)

    def test_field_changes(self):
        fields = {'source_url': 'https://s', 'license_id': 'MIT', 'categories': ['mobs', 'decoration']}
        current = {'body': 'b', 'source_url': 'https://s', 'license': {'id': 'MIT'}, 'categories': ['decoration', 'mobs']}
        self.assertEqual({}, modrinth.field_changes(fields, current, 'b'))
        self.assertEqual({'body': 'new', 'license_id': 'MIT'}, modrinth.field_changes(fields, dict(current, license={'id': 'ARR'}), 'new'))

    def test_disclosure(self):
        wanted = {'type': 'ai_content', 'uses': ['text', 'code'], 'note': 'n'}
        change = modrinth.disclosure_change(wanted, None)
        self.assertEqual({'set': [{'type': 'ai_content', 'note': 'n', 'uses': ['code', 'text']}], 'remove': []}, change)
        same = {'disclosures': [{'type': 'ai_content', 'uses': ['code', 'text'], 'note': 'n', 'lock_status': 'unlocked'}]}
        self.assertIsNone(modrinth.disclosure_change(wanted, same))
        self.assertIsNotNone(modrinth.disclosure_change(wanted, {'disclosures': [{'type': 'ai_content', 'uses': ['code'], 'note': 'n'}]}))

    def test_pinned_description(self):
        f = ROOT / 'build/modrinth/description.md'
        if not f.is_file():
            if os.environ.get('REQUIRE_DESCRIPTION') == '1':
                self.fail(f'{f} is missing (gradlew modrinthDescription)')
            self.skipTest('build/modrinth/description.md not built (gradlew modrinthDescription)')
        md = f.read_text(encoding='utf-8')
        self.assertLessEqual(len(md), modrinth.BODY_MAX)
        self.assertEqual(md, (ROOT / 'build/curseforge/description.md').read_text(encoding='utf-8'), 'the same Markdown as CurseForge')
        images = re.findall(r'!\[[^\]]*\]\(([^)\s]+)\)', md)
        self.assertTrue(images)
        for url in images:
            self.assertRegex(url, r'^https://raw\.githubusercontent\.com/0verEngineer/BettaCraft/[0-9a-f]{40}/docs/images/[^/+]+$')
        for url in re.findall(r'(?<!!)\[[^\]]*\]\(([^)\s]+)\)', md):
            self.assertRegex(url, r'^(https?:|mailto:|#)', 'no relative link left')
        self.assertIn('AI disclosure: developed with the help of AI coding tools.', md)


class DryRuns(unittest.TestCase):
    """Both commands end to end as a manual workflow run does them, without a token: nothing is sent."""

    def run_main(self, argv, loader='neoforge'):
        keys = [k for k in os.environ if k.startswith(('MODRINTH_', 'GITHUB_'))] + ['IS_TAG', 'INPUT_LOADER']
        saved = {k: os.environ.get(k) for k in keys}
        for k in keys:
            os.environ.pop(k, None)
        os.environ.update(IS_TAG='false', INPUT_LOADER=loader)
        out = io.StringIO()
        try:
            with contextlib.redirect_stdout(out):
                code = modrinth.main(argv)
        finally:
            for k, v in saved.items():
                if v is None:
                    os.environ.pop(k, None)
                else:
                    os.environ[k] = v
        return code, out.getvalue()

    def test_version_dry_run(self):
        with tempfile.TemporaryDirectory() as tmp:
            notes = pathlib.Path(tmp) / 'notes.md'
            notes.write_text('### Added\n- things\n', encoding='utf-8')
            jar = pathlib.Path(tmp) / 'x.jar'
            jar.write_bytes(b'PK\x03\x04jar')
            for loader in ('neoforge', 'fabric'):
                code, out = self.run_main(['version', '--jar', str(jar), '--changelog', str(notes), '--dry-run'], loader)
                self.assertEqual(0, code, out)
                self.assertIn('DRY RUN, not sent: POST https://api.modrinth.com/v2/version', out)
                payload = json.loads(out[out.index('{'):out.index('\n}') + 2])
                self.assertEqual([loader], payload['loaders'])

    def test_project_dry_run(self):
        with tempfile.TemporaryDirectory() as tmp:
            desc = pathlib.Path(tmp) / 'd.md'
            desc.write_text('# Bettacraft\n', encoding='utf-8')
            code, out = self.run_main(['project', '--description', str(desc), '--dry-run'])
            self.assertEqual(0, code, out)
            n = len(modrinth.load_gallery())
            self.assertIn(f'gallery: 0 to delete, {n} to upload', out)
            self.assertIn('DRY RUN, not sent: PATCH https://api.modrinth.com/v3/project/bettacraft/disclosures', out)
            self.assertIn('DRY RUN, not sent: PATCH https://api.modrinth.com/v2/project/bettacraft/icon?ext=png', out)
            self.assertNotIn('HTTP', out)


if __name__ == '__main__':
    unittest.main(verbosity=2)
