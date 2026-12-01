# CLAUDE.md

A notes app, built step by step by AI agents. The current step and the rules for growing the
project are in [docs/plan.md](docs/plan.md). Read it before you start. The process as it is today (who does what when, labels, comments, checks)
is in [docs/process.md](docs/process.md): update it at the end of every step.

- Stack: Spring Boot 4 (Java 25, Gradle) serves a React app (Vite, pnpm) from `frontend/`.
  PostgreSQL. Fly.io.
- Build and test: `./gradlew build` (needs Docker for the Testcontainers database).
- Format: `./gradlew format` fixes Java (Spotless) and frontend (Prettier); `./gradlew build` fails on unformatted code.
- Spelling: `./gradlew build` also fails on typos (`typos` for English, `_typos.toml`; cspell for the
  German files, `frontend/cspell.json`). A correct word that is unknown goes into the word list of
  that config, never into an inline ignore. `.devcontainer/install-typos.sh` installs `typos`.
- Markdown (`*.md`, rules in `.markdownlint.jsonc`) is linted with markdownlint-cli2: `./gradlew build` fails on findings, `pnpm run lint:md` in `frontend/` runs it alone, and `.githooks/pre-commit` runs it on commits with `.md` files.
- Diagrams: a ```` ```mermaid ```` block in a `*.md` must render. `./gradlew build` fails on one that
  does not (`.github/diagrams.sh`, needs Chrome; also in `.githooks/pre-commit`).
- Run locally: `./gradlew bootTestRun` (port 8080, login dev/dev), and for frontend work also
  `pnpm dev` in `frontend/` (port 5173, proxies `/api`).
- Deploy: every push to `main` is built, tested and deployed by `.github/workflows/ci.yml`.
- Backend in onion rings under `de.fourteen.notes`; dependencies point inwards only, and
  `OnionArchitectureTest` checks it:
  - `domain`: models, rules and ports (`NoteRepository`, `GitHub`), plain Java only (plus the
    nullness annotations of `org.jspecify.annotations`). Failures are a `DomainException` with a
    kind.
  - `application`: one service per use case area, validates input and works only on the ports.
  - `infrastructure`: implements the ports (JDBC, GitHub REST) and the configuration around them.
  - `web`: thin controllers, request/response records, security, and the mapping of a
    `DomainException` kind to an HTTP status.
- Types: the compiler and the build carry invariants, so make an illegal state impossible to write
  instead of checking for it. `./gradlew build` fails on:
  - a null where none is declared (NullAway; every package of `src/main` is `@NullMarked`, a value
    that may be null is `@Nullable`) and a `switch` over an enum without a case for every value
    (do not add a `default` to silence it); in the frontend `tsc` with `noUncheckedIndexedAccess`
    and `exactOptionalPropertyTypes`;
  - `frontend/src/api.d.ts` that differs from the API. The frontend types are generated: after a
    change of the API run `./gradlew test -x frontendBuild --tests '*OpenApiSpecTest'` and
    `.github/api-types.sh write`, and commit the file;
  - the domain: no `String`, number or boxed number as a field or in a public signature (wrap all
    primitives: `NoteText`, `IssueNumber`, ...; a record with only that one value is the wrapper,
    an exception is exempt), and a class with a collection has no other field (first-class
    collections: `Steps`, `ActiveRuns`). `DomainTypesTest` checks both, with no list of allowed
    cases.
  Fix the type, do not silence the check. A suppression (`@SuppressWarnings` for NullAway or Error
  Prone, `@ts-expect-error`, `@ts-ignore`, `as any`) needs a comment that gives the real reason;
  the review agent reads it. Do not loosen a flag in `build.gradle` or `tsconfig.json`, or a rule
  in `DomainTypesTest` or `TypeSensorTest`.
- Add only what the current step needs. No tool, layer or abstraction "for later".
- English for code, docs and commit messages. Exception: the JGiven acceptance tests in
  `src/test/java/.../acceptance` (test names, stage methods) are German like the scenarios they
  implement. Conventional Commits. Commit directly to `main` in a
  local session (admins are exempt from the branch protection). Agents in GitHub Actions never
  push to `main`: they work on a branch `agent/issue-<n>` and open a pull request.
- Coding agent on a pull request, two phases: first only the acceptance tests, stages, fakes and
  compiling stubs; after a green `acceptance` the production code, with those files unchanged. A
  commit that must change them ends its message with the line `Phase: 1`.
- Parallel local sessions: each session works in its own git worktree (`claude -w <name>`, in
  `.claude/worktrees/<name>`), never in the main checkout. Stage only your own files
  (`git add <paths>`, no `git add -A`). To deliver: `git fetch && git rebase origin/main`,
  `./gradlew build`, `git push origin HEAD:main` (a push that is not a fast-forward is refused:
  rebase again). `.githooks/pre-commit` refuses commits on `main` in the main checkout while
  another worktree exists. Run the app (`bootTestRun`, `pnpm dev`) in one session at a time
  (ports 8080 and 5173).
- GitHub org FOURTEEN-AI: use `GH_TOKEN="$GH_TOKEN_FOURTEEN_AI" gh …`. Never print the token.

## Demo tour

Every pull request description of the coding agent contains a guided demo for its preview app,
which the preview bar shows step by step. It is a fenced block with the info string `demo` and a
JSON list of steps, in the order a human tries the change:

````markdown
```demo
[
  {"do": "Write a note and save it", "expect": "It appears at the top of the list", "selector": "main form textarea"},
  {"do": "Click the trash icon of the note", "expect": "The note disappears", "selector": "main li .icon-button"},
  {"do": "Reload the page", "expect": "The note is still gone"}
]
```
````

- `do`: what the human does, in German, like the app. `expect`: what they should see then.
- `selector` (optional): a CSS selector for the element the step is about, taken from the code as
  it is after the change. It may match an element that appears only after an earlier step. A
  click on it moves the tour on; leave it out for steps without an element.
- Keep the block up to date with every later commit on the pull request.

## Skills

Skills live in `.claude/skills/`. Add a skill here in the same change that creates it.

- `grill-me`: interviews the user about a plan or design until shared understanding is reached.
- `modularity-review`, `modularity-design` (with the helpers `balanced-coupling` and
  `modularity-document`): review or design modularity with the Balanced Coupling model. Copied
  from [vladikk/modularity](https://github.com/vladikk/modularity) by Vlad Khononov with his
  permission, CC BY-NC-SA 4.0 ([license](.claude/skills/MODULARITY-LICENSE)); changed only the
  skill names.
