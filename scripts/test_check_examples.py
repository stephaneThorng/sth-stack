"""Tests of check_examples.py: a snippet line must exist in the compiled example of its language."""

import tempfile
import unittest
from pathlib import Path

import check_examples

DOC = """# Java examples

## EX-01 — Identifier
```java
public record OrderId(UUID value) {
    // constructor: elided
}
```
"""

SOURCE = """package com.example;

public record OrderId(UUID value) {
    public OrderId {}
}
"""


class CheckExamplesTest(unittest.TestCase):

    def setUp(self) -> None:
        self.directory = tempfile.TemporaryDirectory()
        self.root = Path(self.directory.name)
        self.doc = self.root / "conventions/languages/java-examples.md"
        self.source = self.root / "examples/java/src/main/java/OrderId.java"
        self.doc.parent.mkdir(parents=True)
        self.source.parent.mkdir(parents=True)
        self.doc.write_text(DOC, encoding="utf-8")
        self.source.write_text(SOURCE, encoding="utf-8")

    def tearDown(self) -> None:
        self.directory.cleanup()

    def test_accepts_snippets_taken_from_the_code(self) -> None:
        self.assertEqual([], check_examples.check(self.root))

    def test_reports_a_snippet_line_missing_from_the_code(self) -> None:
        self.doc.write_text(DOC.replace("UUID value", "String value"), encoding="utf-8")

        errors = check_examples.check(self.root)

        self.assertEqual(["languages/java-examples.md:5: not in examples/java: public record OrderId(String value) {"],
                         errors)

    def test_ignores_installed_dependencies_and_build_output(self) -> None:
        self.doc.write_text(DOC.replace("UUID value", "String value"), encoding="utf-8")
        for folder in ("node_modules/some-library", "build/generated"):
            copy = self.root / "examples/java" / folder / "OrderId.ts"
            copy.parent.mkdir(parents=True)
            copy.write_text("public record OrderId(String value) {", encoding="utf-8")

        self.assertEqual(1, len(check_examples.check(self.root)))

    def test_reports_an_examples_file_without_compiled_code(self) -> None:
        (self.root / "conventions/languages/kotlin-examples.md").write_text(DOC, encoding="utf-8")

        self.assertEqual(["languages/kotlin-examples.md: no examples/kotlin folder"], check_examples.check(self.root))


if __name__ == "__main__":
    unittest.main()
