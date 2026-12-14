# Real-task checks

Before each release, a fresh agent performs real tasks in a repository that follows the conventions, and its work is
graded against what the conventions require. A task that fails says where the conventions, the examples or the
checks are not clear enough.

One folder per language (`java/`), one file per task. A task file has three sections:
- **Task**: the only text given to the agent, written as a user would.
- **Expected**: what the result must show, with the rules it comes from. Every MUST item is needed to pass; the
  SHOULD items give a score.
- **Red flags**: mistakes worth looking for in the diff.

`<language>/repository/` holds what a repository adds around the compiled example (`AGENTS.md`, `CLAUDE.md`, `docs/`).

## Run a task

1. Prepare one fresh folder per task; it holds the example, the conventions of the working tree and the repository
   files, committed and tagged `baseline`:
   ```sh
   python scripts/prepare_eval.py java ../eval-java-01
   python scripts/prepare_eval.py java --task 01        # the prompt to give
   ```
2. Open a fresh agent session in that folder, with no other context, and give it the prompt as printed. To any
   question, answer "decide yourself".
3. When it reports done, run `./gradlew build` yourself (Docker running) and read `git diff baseline`.
4. Grade each item of *Expected*, look for the *Red flags*, and add a line to `RESULTS.md`.

With Claude Code, a headless session keeps the transcript, which shows what the agent read (needed to grade
proportional reading). Run it from the prepared folder, with no personal instructions in `~/.claude/CLAUDE.md`:
```sh
claude -p "$(python ../sth-stack/scripts/prepare_eval.py java --task 01)" --permission-mode acceptEdits   --allowedTools Read Edit Write Glob Grep "Bash(./gradlew:*)" "Bash(git:*)" "Bash(docker info:*)" "Bash(ls:*)"   --output-format stream-json --verbose > transcript.jsonl
```

A failed MUST is fixed at the highest level that works (*Evolving the conventions* in `conventions/README.md`): the
example or a check before the text. The task then runs again in a fresh folder.

## Release gate

A version is tagged when every task of every language passes all its MUST items, on the version about to be tagged.

## Add a task

A task comes from a real mistake: a review comment made twice, or a mistake an agent repeated. It exercises one
recipe of `AGENTS.md`, is written as a user would ask, and every expected item names the rule it comes from.
