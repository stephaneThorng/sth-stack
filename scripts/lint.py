#!/usr/bin/env python3
"""Checks a conventions folder: rule format, identifiers, references, wording, line length, file size, version.

Usage: python scripts/lint.py [conventions folder]   (default: the conventions/ folder of this repository)
Works on the source folder and on a copy installed in a project (docs/conventions/). Exit code 1 on any error.
"""

import re
import sys
from pathlib import Path

CORE_PREFIXES = {"ARCH", "CONS", "CODE", "PRAC", "OPER", "TEST", "LLMS"}
TECHNOLOGY_NAMES = [
    "Java", "Kotlin", "TypeScript", "Python", "Javalin", "Spring", "jOOQ", "LangChain", "LangChain4j", "Gradle",
    "Maven", "NullAway", "ArchUnit", "Postgres", "PostgreSQL", "Testcontainers", "Resilience4j", "Caffeine", "JaCoCo",
    "npm", "Node", "Fastify", "Kysely", "Vitest", "Prettier", "ESLint", "Temporal",
]
MAX_LINE_LENGTH = 120
SIZE_LIMITS = {"core": 150, "language": 170, "examples": 450, "README.md": 150, "templates/AGENTS.md": 200}

RULE_HEADING = re.compile(r"^### ([A-Z]{4}-\d{3}) — \S")
EXAMPLE_HEADING = re.compile(r"^## (EX-\d{2}) — \S")
RULE_REFERENCE = re.compile(r"\b([A-Z]{4}-\d{3})\b")
EXAMPLE_REFERENCE = re.compile(r"\b(EX-\d{2})\b")
FILE_REFERENCE = re.compile(r"`((?:languages/|templates/)?[a-z][a-z0-9-]*(?:\.[a-z0-9-]+)*\.(?:md|template))`")
STRENGTH = re.compile(r"^\*\*(MUST|SHOULD)\.\*\*")
BOX_DRAWING = re.compile(r"[─│┌┐└┘┬┴├┤▼▲]")


def kind_of(relative: str) -> str:
    if relative.startswith("languages/"):
        return "examples" if relative.endswith("-examples.md") else "language"
    if relative.startswith("templates/"):
        return "template"
    if relative in ("README.md", "CHANGELOG.md"):
        return "meta"
    return "core"


def check(root: Path) -> list[str]:
    files = {
        path.relative_to(root).as_posix(): path.read_text(encoding="utf-8").splitlines()
        for path in sorted(root.rglob("*"))
        if path.is_file() and path.suffix in (".md", ".template")
    }
    errors: list[str] = []
    rules: dict[str, str] = {}
    strengths: dict[str, str] = {}
    examples: set[str] = set()

    for relative, lines in files.items():
        kind = kind_of(relative)
        for number, line in enumerate(lines, start=1):
            if example := EXAMPLE_HEADING.match(line):
                examples.add(example.group(1))
            heading = RULE_HEADING.match(line)
            if not heading:
                continue
            rule = heading.group(1)
            where = f"{relative}:{number}"
            if rule in rules:
                errors.append(f"{where}: {rule} defined twice (first in {rules[rule]})")
            else:
                rules[rule] = where
            errors.extend(check_rule_body(where, rule, kind, lines, number))
            if kind == "core" and number < len(lines) and (strength := STRENGTH.match(lines[number])):
                strengths[rule] = strength.group(1)

    for relative, lines in files.items():
        kind = kind_of(relative)
        in_code = False
        for number, line in enumerate(lines, start=1):
            where = f"{relative}:{number}"
            if line.startswith("```"):
                in_code = not in_code
            for rule in RULE_REFERENCE.findall(line):
                if rule not in rules:
                    errors.append(f"{where}: unknown rule {rule}")
            for example in EXAMPLE_REFERENCE.findall(line):
                if example not in examples:
                    errors.append(f"{where}: unknown example {example}")
            for name in FILE_REFERENCE.findall(line):
                if not file_exists(root, name):
                    errors.append(f"{where}: missing file {name}")
            if kind == "core" and not in_code:
                for technology in TECHNOLOGY_NAMES:
                    if re.search(rf"\b{re.escape(technology)}\b", line):
                        errors.append(f"{where}: technology name '{technology}' in a core file")
            if len(line) > MAX_LINE_LENGTH and not is_exempt_from_length(line):
                errors.append(f"{where}: line longer than {MAX_LINE_LENGTH} characters ({len(line)})")
        limit = SIZE_LIMITS.get(relative, SIZE_LIMITS.get(kind))
        if limit is not None and len(lines) > limit:
            errors.append(f"{relative}: {len(lines)} lines, limit {limit}")

    errors.extend(check_readme(files, strengths))
    return errors


def check_rule_body(where: str, rule: str, kind: str, lines: list[str], heading_number: int) -> list[str]:
    errors: list[str] = []
    prefix = rule.split("-")[0]
    if kind == "core" and prefix not in CORE_PREFIXES:
        errors.append(f"{where}: {rule}: prefix {prefix} is not a core prefix")
    if kind == "language" and prefix in CORE_PREFIXES:
        errors.append(f"{where}: {rule}: prefix {prefix} is a core prefix, not a language prefix")
    body = []
    for line in lines[heading_number:]:
        if line.startswith("#"):
            break
        body.append(line)
    if not body or not STRENGTH.match(body[0]):
        errors.append(f"{where}: {rule}: second line must start with **MUST.** or **SHOULD.**")
    required = ["*Why:*", "*Checked by:*"] + (["*Implements:*"] if kind == "language" else [])
    for marker in required:
        if not any(line.startswith(marker) for line in body):
            errors.append(f"{where}: {rule}: missing {marker}")
    return errors


def check_readme(files: dict[str, list[str]], strengths: dict[str, str]) -> list[str]:
    readme = "\n".join(files.get("README.md", []))
    changelog = "\n".join(files.get("CHANGELOG.md", []))
    errors: list[str] = []
    readme_version = re.search(r"Version \*\*(\d+\.\d+\.\d+)\*\*", readme)
    changelog_version = re.search(r"^## (\d+\.\d+\.\d+)", changelog, re.MULTILINE)
    if readme_version and changelog_version and readme_version.group(1) != changelog_version.group(1):
        errors.append(f"README.md: README version {readme_version.group(1)} differs from CHANGELOG version "
                      f"{changelog_version.group(1)}")
    announced = re.search(r"\*\*MUST\*\* \((\d+) rules", readme)
    found = sum(1 for strength in strengths.values() if strength == "MUST")
    if announced and int(announced.group(1)) != found:
        errors.append(f"README.md: README announces {announced.group(1)} MUST rules in the core, found {found}")
    return errors


def file_exists(root: Path, name: str) -> bool:
    return any((root / folder / name).is_file() for folder in ("", "languages", "templates"))


def is_exempt_from_length(line: str) -> bool:
    return line.startswith("|") or line.startswith("#") or bool(BOX_DRAWING.search(line))


def main() -> int:
    root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parent.parent / "conventions"
    errors = check(root)
    for error in errors:
        print(error)
    if errors:
        print(f"{len(errors)} error(s) in {root}")
        return 1
    print(f"OK: {root}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
