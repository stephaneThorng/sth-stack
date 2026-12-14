#!/usr/bin/env python3
"""Checks that every examples file quotes compiled code: each line of a code block must exist in examples/<language>.

Usage: python scripts/check_examples.py [repository root]   (default: this repository)
A line that is only a `//` comment is free text (it stands for elided code). Blank lines and indentation are ignored.
Exit code 1 on any error.
"""

import sys
from pathlib import Path

SOURCE_SUFFIXES = {".java", ".kt", ".ts", ".tsx", ".py"}
IGNORED_FOLDERS = {"build", "node_modules", ".gradle", "dist", "coverage"}


def check(root: Path) -> list[str]:
    errors: list[str] = []
    for doc in sorted((root / "conventions" / "languages").glob("*-examples.md")):
        language = doc.name.removesuffix("-examples.md")
        relative = f"languages/{doc.name}"
        examples = root / "examples" / language
        if not examples.is_dir():
            errors.append(f"{relative}: no examples/{language} folder")
            continue
        code = source_lines(examples)
        for number, line in snippet_lines(doc):
            if line not in code:
                errors.append(f"{relative}:{number}: not in examples/{language}: {line}")
    return errors


def source_lines(folder: Path) -> set[str]:
    return {
        line.strip()
        for path in folder.rglob("*")
        if path.is_file() and path.suffix in SOURCE_SUFFIXES and not IGNORED_FOLDERS & set(path.relative_to(folder).parts)
        for line in path.read_text(encoding="utf-8").splitlines()
    }


def snippet_lines(doc: Path) -> list[tuple[int, str]]:
    lines: list[tuple[int, str]] = []
    in_code = False
    for number, raw in enumerate(doc.read_text(encoding="utf-8").splitlines(), start=1):
        if raw.startswith("```"):
            in_code = not in_code
            continue
        line = raw.strip()
        if in_code and line and not line.startswith("//"):
            lines.append((number, line))
    return lines


def main() -> int:
    root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent.parent
    errors = check(root)
    for error in errors:
        print(error)
    if errors:
        print(f"{len(errors)} error(s): an examples file quotes code that is not in examples/")
        return 1
    print(f"OK: every snippet is in {root / 'examples'}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
