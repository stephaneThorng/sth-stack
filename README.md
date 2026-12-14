# sth-stack

Project conventions for AI-assisted development. Independent of any tech stack and of any personal workflow: the
stack is chosen in each repository, and the conventions describe the result, whatever tools or agents produced it.

Installed in a repository, they give people and coding agents one place to learn how the code is organized, named,
tested and operated, so that a change fits the first time.

## Layout

| Folder | What it holds |
|---|---|
| `conventions/` | What is copied into each repository as `docs/conventions/`: the rules, the language files, the templates. Start with `conventions/README.md`. |
| `examples/` | The examples of each language as code that compiles and passes its tests: `examples/java` for `java-examples.md`, `examples/typescript` for `typescript-examples.md`. Not copied into repositories. |
| `evals/` | Real tasks given to a fresh agent before each release, with what the result must show. See `evals/README.md`. |
| `scripts/` | `sync.py` installs or updates `docs/conventions/` in a repository; `lint.py` checks the conventions folder (rule format, identifiers, references, wording, size, version); `check_examples.py` checks that every line of an examples file exists in `examples/`; `prepare_eval.py` prepares a real-task check. |

Planned: real-task checks for TypeScript (`evals/typescript`).

## Checks

```sh
python scripts/lint.py                          # the source folder
python scripts/lint.py path/to/docs/conventions # a copy installed in a repository
python scripts/check_examples.py                # the examples files quote compiled code
cd examples/java && ./gradlew build             # the Java examples compile and pass (Java 25, Docker running)
cd examples/typescript && npm ci && npm run check  # the TypeScript examples (Node 26, Docker running)
cd scripts && python -m unittest                # the scripts' own tests
```

Python 3.10 or later, no dependency. A test skipped for lack of Docker has not passed.

## Install in a repository

```sh
python scripts/sync.py path/to/repository                  # install, or update to the latest tag
python scripts/sync.py path/to/repository --version 0.3.1  # a given version
python scripts/sync.py path/to/repository --check          # installed version, files changed in place (exit 1)
```

A first install copies the templates the repository lacks (`AGENTS.md`, `CLAUDE.md`, `docs/DEVIATIONS.md`,
`docs/GLOSSARY.md`) and never overwrites a file; fill them as *Install and update* in `conventions/README.md` says.
An update replaces `docs/conventions/` as a whole, writes the version into `AGENTS.md` and prints the `CHANGELOG.md`
entries to apply. It refuses a copy changed in place (adaptations belong in `docs/DEVIATIONS.md` or `AGENTS.md`) and
an older version; `--force` overrides both.

## Changing the conventions

Follow *Evolving the conventions* in `conventions/README.md`. A change to an examples file starts in `examples/`:
change the code and its tests, then quote it. Every change keeps every check above green and
gets a `conventions/CHANGELOG.md` entry; a release is a git tag named after the version (`v0.3.0`), set once the
real-task checks of `evals/` pass.
