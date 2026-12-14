# sth-stack

Project conventions for AI-assisted development. Independent of any tech stack and of any personal workflow: the
stack is chosen in each repository, and the conventions describe the result, whatever tools or agents produced it.

Installed in a repository, they give people and coding agents one place to learn how the code is organized, named,
tested and operated, so that a change fits the first time.

## Layout

| Folder | What it holds |
|---|---|
| `conventions/` | What is copied into each repository as `docs/conventions/`: the rules, the language files, the templates. Start with `conventions/README.md`. |
| `scripts/` | `lint.py` checks the conventions folder (rule format, identifiers, references, wording, size, version). |

Planned: `examples/` (the examples of each language as compiled, tested code), `evals/` (real tasks given to a fresh
agent before each release), `scripts/sync` (install or update `docs/conventions/` in a repository from a tag), and a
TypeScript language file.

## Checks

```sh
python scripts/lint.py                          # the source folder
python scripts/lint.py path/to/docs/conventions # a copy installed in a repository
cd scripts && python -m unittest test_lint      # the lint's own tests
```

Python 3.10 or later, no dependency.

## Install in a repository

Until `scripts/sync` exists: copy `conventions/` to the repository's `docs/conventions/`, then follow
*Install and update* in `conventions/README.md`.

## Changing the conventions

Follow *Evolving the conventions* in `conventions/README.md`. Every change keeps `python scripts/lint.py` green and
gets a `conventions/CHANGELOG.md` entry; a release is a git tag named after the version (`v0.3.0`).
