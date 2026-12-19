#!/usr/bin/env python3
"""M78: tests of tools/ci/release_body.py (the text of the one GitHub release). python3 -I tools/ci/test_release_body.py"""
import os
import sys
import unittest

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import release_body  # noqa: E402

MASTER = """The intro of master.

### Fixed
- Moving tanks (Create trains, bearings) no longer write info lines for every move; they are in the debug log area
  `tank`.
- A tank moved by Create no longer loses its data.
"""


def changelog(version, body):
    return "# Changelog\n\n## [Unreleased]\n\n### Fixed\n- later\n\n## [" + version + "] - 2026-12-08\n\n" + body + \
        "\n## [1.0.0] - 2026-01-01\n\n### Fixed\n- old\n\n[1.0.0]: https://x\n"


class ReleaseBodyTest(unittest.TestCase):
    def test_section_is_the_version_only(self):
        lines = release_body.section(changelog("1.66.0", "### Fixed\n- a\n"), "1.66.0")
        self.assertEqual(["", "### Fixed", "- a", ""], lines)
        self.assertIsNone(release_body.section(changelog("1.66.0", ""), "1.67.0"))

    def test_entries_join_wrapped_lines(self):
        e = release_body.entries(MASTER.splitlines())
        self.assertEqual(2, len(e))
        self.assertEqual(("Fixed", "Moving tanks (Create trains, bearings) no longer write info lines for every move; "
                          "they are in the debug log area `tank`."), e[0])

    def test_port_only_entries_grouped_by_versions(self):
        port = """Another intro wording.

### Fixed
- Moving tanks no longer write info lines for every move; they are in the debug log area `tank`.
- The food maker made nothing once a product was chosen.
"""
        own = port + "\n### Minecraft 26.3\n- Everything above as on 1.21.1.\n"
        text = release_body.body(MASTER, "1.66.0", [("26.1.2", changelog("1.66.0", port)), ("26.2", changelog("1.66.0", port)),
                                                    ("26.3", changelog("1.66.0", own)), ("26.4", None)])
        self.assertTrue(text.startswith(MASTER.rstrip("\n")))
        extra = text[len(MASTER.rstrip("\n")):]
        self.assertIn(release_body.HEADING, extra)
        self.assertIn("### Minecraft 26.1.2, 26.2, 26.3\n\n#### Fixed\n\n- The food maker made nothing", extra)
        self.assertIn("### Minecraft 26.3\n\n- Everything above as on 1.21.1.", extra)
        self.assertNotIn("Moving tanks", extra, "a reworded entry of master is master's")
        self.assertNotIn("intro", extra.lower())
        self.assertNotIn("later", extra, "Unreleased is not the version")
        self.assertEqual(1, extra.count("The food maker"))

    def test_nothing_extra_when_the_ports_match(self):
        text = release_body.body(MASTER, "1.66.0", [("26.2", changelog("1.66.0", MASTER))])
        self.assertEqual(MASTER.rstrip("\n") + "\n", text)

    def test_wrap_like_the_changelog(self):
        w = release_body.wrap("word " * 40)
        self.assertTrue(w.startswith("- word"))
        self.assertTrue(all(len(l) <= 120 for l in w.splitlines()))
        self.assertTrue(all(l.startswith("  ") for l in w.splitlines()[1:]))


if __name__ == "__main__":
    unittest.main()
