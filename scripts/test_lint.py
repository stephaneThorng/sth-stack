"""Tests of lint.py: each test builds a small valid conventions folder, breaks one thing, and expects one error."""

import tempfile
import unittest
from pathlib import Path

import lint

CORE = """# Architecture

### ARCH-001 — Layers
**MUST.** Organize the code in layers (see TEST-001 and EX-01).
*Why:* a reader finds any piece of code.
*Checked by:* review.
"""

TESTING = """# Testing

### TEST-001 — Unit tests
**SHOULD.** Test the domain without mocks.
*Why:* fast feedback.
*Checked by:* build.
"""

LANGUAGE = """# Java

### JAVA-001 — Null checking
**MUST.** Annotate every class.
*Implements:* ARCH-001
*Why:* nullness is part of the type.
*Checked by:* build.
"""

EXAMPLES = """# Java examples

## EX-01 — Identifier value object
Rules: ARCH-001.
"""

README = """# Development conventions

Version **1.2.0** · see `CHANGELOG.md`, `architecture.md` and `languages/java.md`.

| | **MUST** (1 rules in the core, plus the language file's) | **SHOULD** |
"""

CHANGELOG = """# Changelog

## 1.2.0 — 2026-12-14

- Something.
"""


def write_valid_folder(root: Path) -> None:
    files = {
        "README.md": README,
        "CHANGELOG.md": CHANGELOG,
        "architecture.md": CORE,
        "testing.md": TESTING,
        "languages/java.md": LANGUAGE,
        "languages/java-examples.md": EXAMPLES,
        "templates/AGENTS.md": "# AGENTS.md\n\nRead `docs/GLOSSARY.md` (ARCH-001).\n",
    }
    for name, content in files.items():
        path = root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")


class LintTest(unittest.TestCase):

    def setUp(self) -> None:
        self.directory = tempfile.TemporaryDirectory()
        self.root = Path(self.directory.name)
        write_valid_folder(self.root)

    def tearDown(self) -> None:
        self.directory.cleanup()

    def replace(self, name: str, old: str, new: str) -> None:
        path = self.root / name
        content = path.read_text(encoding="utf-8")
        self.assertIn(old, content)
        path.write_text(content.replace(old, new), encoding="utf-8")

    def errors(self) -> list[str]:
        return lint.check(self.root)

    def assert_single_error(self, expected: str) -> None:
        errors = self.errors()
        self.assertEqual(1, len(errors), errors)
        self.assertIn(expected, errors[0])

    def test_accepts_a_valid_folder(self) -> None:
        self.assertEqual([], self.errors())

    def test_reports_a_rule_without_strength(self) -> None:
        self.replace("testing.md", "**SHOULD.** Test", "Test")
        self.assert_single_error("TEST-001: second line must start with **MUST.** or **SHOULD.**")

    def test_reports_a_rule_without_why(self) -> None:
        self.replace("testing.md", "*Why:* fast feedback.\n", "")
        self.assert_single_error("TEST-001: missing *Why:*")

    def test_reports_a_rule_without_checked_by(self) -> None:
        self.replace("testing.md", "*Checked by:* build.\n", "")
        self.assert_single_error("TEST-001: missing *Checked by:*")

    def test_reports_a_language_rule_without_implements(self) -> None:
        self.replace("languages/java.md", "*Implements:* ARCH-001\n", "")
        self.assert_single_error("JAVA-001: missing *Implements:*")

    def test_reports_a_duplicate_identifier(self) -> None:
        self.replace("testing.md", "### TEST-001 — Unit tests", "### ARCH-001 — Unit tests")
        errors = self.errors()
        self.assertTrue(any("ARCH-001 defined twice" in error for error in errors), errors)

    def test_reports_an_unknown_rule_reference(self) -> None:
        self.replace("templates/AGENTS.md", "(ARCH-001)", "(ARCH-042)")
        self.assert_single_error("unknown rule ARCH-042")

    def test_reports_an_unknown_example_reference(self) -> None:
        self.replace("architecture.md", "EX-01", "EX-07")
        self.assert_single_error("unknown example EX-07")

    def test_reports_a_core_prefix_in_a_language_file_and_the_reverse(self) -> None:
        self.replace("testing.md", "### TEST-001 — Unit tests", "### JAVX-001 — Unit tests")
        self.replace("architecture.md", "TEST-001", "JAVX-001")
        self.assert_single_error("JAVX-001: prefix JAVX is not a core prefix")

    def test_reports_a_technology_name_in_the_core(self) -> None:
        self.replace("architecture.md", "Organize the code", "Organize the Spring code")
        self.assert_single_error("technology name 'Spring' in a core file")

    def test_allows_technology_names_in_language_files(self) -> None:
        self.replace("languages/java.md", "Annotate every class.", "Annotate every Spring class.")
        self.assertEqual([], self.errors())

    def test_reports_a_line_longer_than_120_characters(self) -> None:
        self.replace("architecture.md", "a reader finds any piece of code.", "word " * 30)
        self.assert_single_error("line longer than 120 characters")

    def test_ignores_long_table_rows(self) -> None:
        self.replace("architecture.md", "*Checked by:* review.\n", "*Checked by:* review.\n\n| " + "cell | " * 30 + "\n")
        self.assertEqual([], self.errors())

    def test_reports_a_file_over_its_size_limit(self) -> None:
        self.replace("testing.md", "*Checked by:* build.\n", "*Checked by:* build.\n" + "\n" * 200)
        self.assert_single_error("testing.md: 206 lines, limit 150")

    def test_reports_a_reference_to_a_missing_conventions_file(self) -> None:
        self.replace("README.md", "`languages/java.md`", "`languages/kotlin.md`")
        self.assert_single_error("missing file languages/kotlin.md")

    def test_reports_a_readme_version_that_differs_from_the_changelog(self) -> None:
        self.replace("README.md", "Version **1.2.0**", "Version **1.1.0**")
        self.assert_single_error("README version 1.1.0 differs from CHANGELOG version 1.2.0")

    def test_reports_a_wrong_must_count_in_the_readme(self) -> None:
        self.replace("README.md", "(1 rules", "(3 rules")
        self.assert_single_error("README announces 3 MUST rules in the core, found 1")

    def test_counts_only_the_must_rules_of_the_core(self) -> None:
        self.replace("languages/java.md", "### JAVA-001 — Null checking", "### JAVA-001 — Null checking")
        self.replace("testing.md", "**SHOULD.** Test", "**MUST.** Test")
        self.assert_single_error("README announces 1 MUST rules in the core, found 2")


if __name__ == "__main__":
    unittest.main()
