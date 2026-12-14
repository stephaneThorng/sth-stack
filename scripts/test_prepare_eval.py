"""Tests of prepare_eval.py: a fake source repository prepared into a fresh git repository."""

import subprocess
import tempfile
import unittest
from pathlib import Path

import prepare_eval


def write(root: Path, files: dict[str, str]) -> None:
    for name, content in files.items():
        path = root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")


class PrepareEvalTest(unittest.TestCase):

    def setUp(self) -> None:
        self.directory = tempfile.TemporaryDirectory()
        root = Path(self.directory.name)
        self.source = root / "source"
        self.destination = root / "eval"
        write(self.source, {
            "conventions/README.md": "Version **2.0.0** · see `CHANGELOG.md`.\n",
            "examples/java/build.gradle.kts": "plugins { java }\n",
            "examples/java/build/classes/Stale.class": "stale",
            "examples/java/.gradle/cache": "stale",
            "evals/java/repository/AGENTS.md": "# AGENTS.md\n\n## Conventions version\n",
            "evals/java/01-first-task.md": "# 01\n\n## Task\nDo the first thing.\n\n## Expected\n- [ ] MUST: done.\n",
        })

    def tearDown(self) -> None:
        self.directory.cleanup()

    def test_prepares_a_committed_repository_with_the_example_and_the_conventions(self) -> None:
        prepare_eval.prepare(self.source, "java", self.destination)

        self.assertTrue((self.destination / "build.gradle.kts").is_file())
        self.assertTrue((self.destination / "docs/conventions/README.md").is_file())
        self.assertFalse((self.destination / "build").exists())
        self.assertFalse((self.destination / ".gradle").exists())
        self.assertIn("## Conventions version\n2.0.0\n", (self.destination / "AGENTS.md").read_text(encoding="utf-8"))
        status = subprocess.run(["git", "status", "--porcelain"], cwd=self.destination, capture_output=True, text=True)
        self.assertEqual("", status.stdout)
        baseline = subprocess.run(["git", "rev-parse", "baseline"], cwd=self.destination, capture_output=True)
        self.assertEqual(0, baseline.returncode)

    def test_leaves_the_tasks_out_of_the_prepared_repository(self) -> None:
        prepare_eval.prepare(self.source, "java", self.destination)

        self.assertEqual([], list(self.destination.rglob("01-first-task.md")))

    def test_returns_only_the_task_section_of_a_task_file(self) -> None:
        self.assertEqual("Do the first thing.", prepare_eval.task_prompt(self.source, "java", "01"))

    def test_refuses_a_destination_that_is_not_empty(self) -> None:
        write(self.destination, {"something.txt": "x"})

        with self.assertRaisesRegex(prepare_eval.PrepareError, "not empty"):
            prepare_eval.prepare(self.source, "java", self.destination)


if __name__ == "__main__":
    unittest.main()
