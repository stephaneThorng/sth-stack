#!/usr/bin/env python3
"""Installs or updates docs/conventions/ in a repository from a tagged version of this repository.

Usage:
  python scripts/sync.py TARGET                    install or update to the latest tag (vX.Y.Z)
  python scripts/sync.py TARGET --version 0.3.1    install or update to that version
  python scripts/sync.py TARGET --check            installed version, latest version, files changed in place

The installed copy is never edited by hand: a repository adapts a rule in docs/DEVIATIONS.md or AGENTS.md. So an
update refuses to replace a copy changed in place (--force replaces it anyway), and refuses an older version.
A first install also copies the templates the repository does not have yet (AGENTS.md, CLAUDE.md, docs/DEVIATIONS.md,
docs/GLOSSARY.md); a file of the repository is never overwritten. Every sync writes the version into AGENTS.md.
"""

import argparse
import io
import re
import shutil
import subprocess
import sys
import tarfile
from dataclasses import dataclass, field
from pathlib import Path

INSTALL_FOLDER = Path("docs/conventions")
TEMPLATES = {
    "templates/AGENTS.md": "AGENTS.md",
    "templates/CLAUDE.md.template": "CLAUDE.md",
    "templates/DEVIATIONS.md": "docs/DEVIATIONS.md",
    "templates/GLOSSARY.md": "docs/GLOSSARY.md",
}
VERSION = re.compile(r"Version \*\*(\d+\.\d+\.\d+)\*\*")
TAG = re.compile(r"^v(\d+\.\d+\.\d+)$")
VERSION_SECTION = re.compile(r"(^## Conventions version\n)(.*?)(?=^## |\Z)", re.MULTILINE | re.DOTALL)
CHANGELOG_ENTRY = re.compile(r"^## (\d+\.\d+\.\d+)", re.MULTILINE)


class SyncError(Exception):
    pass


@dataclass
class Report:
    version: str
    previous_version: str | None
    changelog: str = ""
    notes: list[str] = field(default_factory=list)


@dataclass
class Status:
    version: str | None
    latest: str
    changed: list[str]


def sync(source: Path, target: Path, version: str | None = None, force: bool = False) -> Report:
    status = check(source, target)
    wanted = version or status.latest
    files = files_of(source, wanted)
    previous = status.version
    if previous and parse(wanted) < parse(previous) and not force:
        raise SyncError(f"{wanted} is older than the installed {previous} (--force to install it anyway)")
    if status.changed and not force:
        raise SyncError("the installed copy was changed in place: " + ", ".join(status.changed)
                        + ". Move the adaptation to docs/DEVIATIONS.md or AGENTS.md, or pass --force to discard it.")
    folder = target / INSTALL_FOLDER
    if folder.exists():
        shutil.rmtree(folder)
    for name, content in files.items():
        path = folder / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(content)
    report = Report(wanted, previous)
    if previous is None:
        report.notes += copy_missing_templates(files, target)
    else:
        report.changelog = changelog_since(files.get("CHANGELOG.md", b"").decode("utf-8"), previous)
    report.notes += write_version_into_agents(target, wanted)
    return report


def check(source: Path, target: Path) -> Status:
    versions = tagged_versions(source)
    if not versions:
        raise SyncError(f"no vX.Y.Z tag in {source}")
    folder = target / INSTALL_FOLDER
    installed = installed_version(folder)
    changed: list[str] = []
    if installed is not None:
        if installed not in versions:
            raise SyncError(f"the installed version {installed} has no tag v{installed}: cannot tell what changed")
        changed = changed_in_place(folder, files_of(source, installed))
    return Status(installed, versions[-1], changed)


def tagged_versions(source: Path) -> list[str]:
    tags = git(source, "tag", "--list", "v*").decode("utf-8").split()
    return sorted((match.group(1) for tag in tags if (match := TAG.match(tag))), key=parse)


def files_of(source: Path, version: str) -> dict[str, bytes]:
    if version not in tagged_versions(source):
        raise SyncError(f"no tag v{version} in {source}")
    archive = tarfile.open(fileobj=io.BytesIO(git(source, "archive", "--format=tar", f"v{version}", "conventions")))
    prefix = "conventions/"
    return {
        member.name[len(prefix):]: archive.extractfile(member).read()   # type: ignore[union-attr]
        for member in archive.getmembers()
        if member.isfile() and member.name.startswith(prefix)
    }


def installed_version(folder: Path) -> str | None:
    readme = folder / "README.md"
    if not readme.is_file():
        return None
    match = VERSION.search(readme.read_text(encoding="utf-8"))
    if not match:
        raise SyncError(f"{readme} names no version: cannot tell what is installed")
    return match.group(1)


def changed_in_place(folder: Path, original: dict[str, bytes]) -> list[str]:
    present = {path.relative_to(folder).as_posix(): path.read_bytes() for path in folder.rglob("*") if path.is_file()}
    names = sorted(set(present) | set(original))
    return [name for name in names if normalized(present.get(name)) != normalized(original.get(name))]


def copy_missing_templates(files: dict[str, bytes], target: Path) -> list[str]:
    notes = []
    for template, destination in TEMPLATES.items():
        path = target / destination
        if template not in files:
            continue
        if path.exists():
            if destination == "CLAUDE.md" and "@AGENTS.md" not in path.read_text(encoding="utf-8"):
                notes.append("CLAUDE.md does not import @AGENTS.md: add the line @AGENTS.md")
            continue
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(files[template])
        notes.append(f"created {destination} from {template}: fill it from the actual code")
    if not (target / "docs/adr").exists():
        notes.append("create docs/adr/ from templates/ADR.md with the first structural decision")
    return notes


def write_version_into_agents(target: Path, version: str) -> list[str]:
    agents = target / "AGENTS.md"
    if not agents.is_file():
        return ["no AGENTS.md: copy docs/conventions/templates/AGENTS.md to the repository root"]
    text = agents.read_text(encoding="utf-8").replace("\r\n", "\n")
    if not VERSION_SECTION.search(text):
        return [f"AGENTS.md has no '## Conventions version' section: add one with {version}"]
    agents.write_text(VERSION_SECTION.sub(lambda match: f"{match.group(1)}{version}\n", text, count=1),
                      encoding="utf-8", newline="\n")
    return []


def changelog_since(changelog: str, previous: str) -> str:
    entries = list(CHANGELOG_ENTRY.finditer(changelog))
    newer = [entry for entry in entries if parse(entry.group(1)) > parse(previous)]
    if not newer:
        return ""
    end = next((entry.start() for entry in entries if parse(entry.group(1)) <= parse(previous)), len(changelog))
    return changelog[newer[0].start():end].strip()


def parse(version: str) -> tuple[int, ...]:
    return tuple(int(part) for part in version.split("."))


def normalized(content: bytes | None) -> bytes | None:
    return None if content is None else content.replace(b"\r\n", b"\n")


def git(source: Path, *arguments: str) -> bytes:
    result = subprocess.run(["git", *arguments], cwd=source, capture_output=True)
    if result.returncode != 0:
        raise SyncError(f"git {' '.join(arguments)} failed: {result.stderr.decode('utf-8', 'replace').strip()}")
    return result.stdout


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("target", type=Path, help="root of the repository to install into")
    parser.add_argument("--version", help="version to install, e.g. 0.3.1 (default: the latest tag)")
    parser.add_argument("--force", action="store_true", help="discard changes made in place, allow an older version")
    parser.add_argument("--check", action="store_true", help="report the installed copy, change nothing")
    arguments = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")   # type: ignore[union-attr]
    source = Path(__file__).resolve().parent.parent
    try:
        if arguments.check:
            status = check(source, arguments.target)
            print(f"installed: {status.version or 'none'}, latest: {status.latest}")
            for name in status.changed:
                print(f"changed in place: {name}")
            return 1 if status.changed else 0
        report = sync(source, arguments.target, arguments.version, arguments.force)
    except SyncError as error:
        print(f"error: {error}", file=sys.stderr)
        return 1
    print(f"docs/conventions/: {report.previous_version or 'none'} -> {report.version}")
    for note in report.notes:
        print(f"- {note}")
    if report.changelog:
        print("\nRead what changed, then adjust AGENTS.md and docs/:\n\n" + report.changelog)
    return 0


if __name__ == "__main__":
    sys.exit(main())
