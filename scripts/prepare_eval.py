#!/usr/bin/env python3
"""Prepares a repository for a real-task check: the compiled example of a language, the conventions of the working
tree (what is about to be released), and the repository files of evals/<language>/repository, committed in a fresh git
repository so that the agent's work shows as a diff.

Usage:
  python scripts/prepare_eval.py java DESTINATION    prepare DESTINATION (missing or empty)
  python scripts/prepare_eval.py java --task 01      print the prompt of task 01, to give to a fresh agent
"""

import argparse
import re
import shutil
import subprocess
import sys
from pathlib import Path

import sync

IGNORED = shutil.ignore_patterns("build", ".gradle", ".idea", "out", "*.class", "node_modules", "coverage")
TASK_SECTION = re.compile(r"^## Task\n(.*?)(?=^## |\Z)", re.MULTILINE | re.DOTALL)


class PrepareError(Exception):
    pass


def prepare(source: Path, language: str, destination: Path) -> None:
    example = source / "examples" / language
    repository = source / "evals" / language / "repository"
    for folder in (example, repository):
        if not folder.is_dir():
            raise PrepareError(f"missing {folder}")
    if destination.exists() and any(destination.iterdir()):
        raise PrepareError(f"{destination} is not empty")
    shutil.copytree(example, destination, ignore=IGNORED, dirs_exist_ok=True)
    shutil.copytree(source / "conventions", destination / sync.INSTALL_FOLDER)
    shutil.copytree(repository, destination, dirs_exist_ok=True)
    version = sync.installed_version(destination / sync.INSTALL_FOLDER)
    if version is None:
        raise PrepareError("the conventions README names no version")
    for note in sync.write_version_into_agents(destination, version):
        raise PrepareError(note)
    identity = ["-c", "user.name=eval", "-c", "user.email=eval@example.com"]
    for command in (["init", "-q"], ["add", "-A"], [*identity, "commit", "-q", "-m", "baseline"], ["tag", "baseline"]):
        subprocess.run(["git", *command], cwd=destination, check=True, capture_output=True)


def task_prompt(source: Path, language: str, number: str) -> str:
    tasks = sorted((source / "evals" / language).glob(f"{number}-*.md"))
    if len(tasks) != 1:
        raise PrepareError(f"expected one task {number} in evals/{language}, found {len(tasks)}")
    match = TASK_SECTION.search(tasks[0].read_text(encoding="utf-8"))
    if not match:
        raise PrepareError(f"{tasks[0].name} has no '## Task' section")
    return match.group(1).strip()


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("language", help="a folder of examples/ and evals/, e.g. java")
    parser.add_argument("destination", type=Path, nargs="?", help="folder to prepare (missing or empty)")
    parser.add_argument("--task", help="print the prompt of this task number instead, e.g. 01")
    arguments = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")   # type: ignore[union-attr]
    source = Path(__file__).resolve().parent.parent
    try:
        if arguments.task:
            print(task_prompt(source, arguments.language, arguments.task))
            return 0
        if arguments.destination is None:
            parser.error("give a destination, or --task")
        prepare(source, arguments.language, arguments.destination)
    except PrepareError as error:
        print(f"error: {error}", file=sys.stderr)
        return 1
    print(f"Prepared {arguments.destination}. Open a fresh agent there and give it only the task prompt:")
    print(f"  python scripts/prepare_eval.py {arguments.language} --task NN")
    return 0


if __name__ == "__main__":
    sys.exit(main())
