"""Tests of sync.py: a temporary source repository with two tagged versions, synced into a temporary target."""

import subprocess
import tempfile
import unittest
from pathlib import Path

import sync

AGENTS_TEMPLATE = "# AGENTS.md\n\n## Conventions version\n<!-- The version in use. -->\n"


def git(folder: Path, *arguments: str) -> None:
    subprocess.run(["git", *arguments], cwd=folder, check=True, capture_output=True)


def write(root: Path, files: dict[str, str]) -> None:
    for name, content in files.items():
        path = root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8", newline="\n")


def release(source: Path, version: str, files: dict[str, str]) -> None:
    write(source, {
        "conventions/README.md": f"# Conventions\n\nVersion **{version}** · see `CHANGELOG.md`.\n",
        **files,
    })
    git(source, "add", "-A")
    git(source, "commit", "-q", "-m", f"release {version}")
    git(source, "tag", f"v{version}")


class SyncTest(unittest.TestCase):

    def setUp(self) -> None:
        self.directory = tempfile.TemporaryDirectory()
        root = Path(self.directory.name)
        self.source = root / "source"
        self.target = root / "target"
        self.source.mkdir()
        self.target.mkdir()
        git(self.source, "init", "-q")
        git(self.source, "config", "user.email", "test@example.com")
        git(self.source, "config", "user.name", "test")
        git(self.source, "config", "core.autocrlf", "false")
        release(self.source, "1.0.0", {
            "conventions/CHANGELOG.md": "# Changelog\n\n## 1.0.0 — 2026-01-01\n\n- First.\n",
            "conventions/architecture.md": "# Architecture\n",
            "conventions/old.md": "# Old\n",
            "conventions/templates/AGENTS.md": AGENTS_TEMPLATE,
            "conventions/templates/CLAUDE.md.template": "@AGENTS.md\n",
            "conventions/templates/DEVIATIONS.md": "# Deviations\n",
            "conventions/templates/GLOSSARY.md": "# Glossary\n",
        })
        (self.source / "conventions/old.md").unlink()
        release(self.source, "1.1.0", {
            "conventions/CHANGELOG.md": "# Changelog\n\n## 1.1.0 — 2026-02-01\n\n- Second.\n\n"
                                        "## 1.0.0 — 2026-01-01\n\n- First.\n",
            "conventions/architecture.md": "# Architecture\n\nMore.\n",
        })

    def tearDown(self) -> None:
        self.directory.cleanup()

    def installed(self, name: str) -> Path:
        return self.target / "docs/conventions" / name

    def test_installs_the_latest_version_and_the_missing_templates(self) -> None:
        report = sync.sync(self.source, self.target)

        self.assertEqual("1.1.0", report.version)
        self.assertEqual("# Architecture\n\nMore.\n", self.installed("architecture.md").read_text(encoding="utf-8"))
        self.assertFalse(self.installed("old.md").exists())
        for name in ("AGENTS.md", "CLAUDE.md", "docs/DEVIATIONS.md", "docs/GLOSSARY.md"):
            self.assertTrue((self.target / name).is_file(), name)
        self.assertIn("## Conventions version\n1.1.0\n", (self.target / "AGENTS.md").read_text(encoding="utf-8"))

    def test_never_overwrites_a_file_of_the_repository(self) -> None:
        write(self.target, {"AGENTS.md": "# Ours\n", "CLAUDE.md": "Ours.\n"})

        report = sync.sync(self.source, self.target, "1.0.0")

        self.assertEqual("# Ours\n", (self.target / "AGENTS.md").read_text(encoding="utf-8"))
        self.assertEqual("Ours.\n", (self.target / "CLAUDE.md").read_text(encoding="utf-8"))
        self.assertIn("CLAUDE.md does not import @AGENTS.md: add the line @AGENTS.md", report.notes)

    def test_updates_an_installed_version_and_reports_the_new_changelog_entries(self) -> None:
        sync.sync(self.source, self.target, "1.0.0")

        report = sync.sync(self.source, self.target)

        self.assertEqual("1.0.0", report.previous_version)
        self.assertFalse(self.installed("old.md").exists())
        self.assertIn("## 1.1.0", report.changelog)
        self.assertNotIn("## 1.0.0", report.changelog)
        self.assertIn("## Conventions version\n1.1.0\n", (self.target / "AGENTS.md").read_text(encoding="utf-8"))

    def test_refuses_to_replace_a_copy_changed_in_place(self) -> None:
        sync.sync(self.source, self.target, "1.0.0")
        write(self.target, {"docs/conventions/architecture.md": "# Edited here\n"})

        with self.assertRaisesRegex(sync.SyncError, "changed in place: architecture.md"):
            sync.sync(self.source, self.target)

    def test_replaces_a_changed_copy_when_forced(self) -> None:
        sync.sync(self.source, self.target, "1.0.0")
        write(self.target, {"docs/conventions/architecture.md": "# Edited here\n"})

        sync.sync(self.source, self.target, force=True)

        self.assertEqual("# Architecture\n\nMore.\n", self.installed("architecture.md").read_text(encoding="utf-8"))

    def test_ignores_line_endings_when_looking_for_changes(self) -> None:
        sync.sync(self.source, self.target, "1.0.0")
        path = self.installed("architecture.md")
        path.write_bytes(path.read_bytes().replace(b"\n", b"\r\n"))

        self.assertEqual([], sync.check(self.source, self.target).changed)

    def test_reports_a_changed_or_added_file_on_check(self) -> None:
        sync.sync(self.source, self.target, "1.0.0")
        write(self.target, {"docs/conventions/architecture.md": "# Edited\n", "docs/conventions/extra.md": "x\n"})

        status = sync.check(self.source, self.target)

        self.assertEqual(["architecture.md", "extra.md"], status.changed)
        self.assertEqual(("1.0.0", "1.1.0"), (status.version, status.latest))

    def test_refuses_to_go_back_to_an_older_version(self) -> None:
        sync.sync(self.source, self.target)

        with self.assertRaisesRegex(sync.SyncError, "1.0.0 is older than the installed 1.1.0"):
            sync.sync(self.source, self.target, "1.0.0")

    def test_refuses_an_unknown_version(self) -> None:
        with self.assertRaisesRegex(sync.SyncError, "no tag v9.9.9"):
            sync.sync(self.source, self.target, "9.9.9")


if __name__ == "__main__":
    unittest.main()
