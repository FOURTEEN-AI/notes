# Process

How an idea becomes production code, as the workflows and the app do it today. The history of
how it grew is in [plan.md](plan.md); this file is updated at the end of every step and describes
only the current state. Derived from `.github/workflows/*.yml`, `.github/acceptance/` and the app.

## From idea to merge

```mermaid
flowchart LR
    idea["Human: idea in production"] -->|label refine| refine["Refine agent"]
    refine -->|questions| chat["Idea chat"]
    chat -->|answer| refine
    refine -->|Gherkin proposal| approve{"Human: Freigeben?"}
    approve -->|no, text answer| refine
    approve -->|label agent| phase1["Coding agent, phase 1: tests"]
    phase1 --> acc{"acceptance"}
    acc -->|red, round| phase1
    acc -->|green| phase2["Coding agent, phase 2: code"]
    phase2 --> checks{"build, smells, review"}
    checks -->|red, round| phase2
    checks -->|green| preview["Preview and demo tour"]
    preview -->|feedback| phase2
    preview -->|merge| prod["Production"]
```

| # | Who | What | Trigger / result |
|---|-----|------|------------------|
| 1 | Human | Submits title and description in production | Issue with label `refine` |
| 2 | Refine agent (`refine.yml`) | Asks at most 3 short questions per round, or proposes a German Gherkin delta against `main`; speaks the language of the domain, no technical terms | Comment `## Refine`; runs on label `refine` and on every `## Idea chat` comment |
| 3 | Human | Answers in the idea chat (new round), or presses "Freigeben" | Comment `## Idea chat`, or comment `## Acceptance criteria` (copy of the proposal) and label `refine` -> `agent` |
| 4 | Coding agent, phase 1 (`agent.yml`) | Writes only JGiven acceptance tests, stages, fakes, compiling stubs; opens the pull request `agent/issue-<n>` with the demo tour | Label `agent` |
| 5 | `acceptance` | Compares tests with the approved delta (a `Szenariogrundriss` is one case per row of `Beispiele:`, a parameterized test is one case per parameter), judges changed stage/fake methods (in phase 1 the production code may be a stub: missing behaviour behind it is no finding) | Green: comment `## Acceptance checked <sha>`, starts phase 2. Red: `## Acceptance round <n>`, starts the agent |
| 6 | Coding agent, phase 2 | Writes the production code; the checked tests must stay unchanged | Started by `acceptance`; push |
| 7 | `build`, `image-scan`, `acceptance`, `smells`, `review` | Build and tests; scan of the container image; check again; habit-hooks over the changed files, then the review agent (both only after phase 2; `review` only after a green `smells`) | Red smells: `## Smell round <n>`, red review: `## Review round`, each starts the agent |
| 8 | Preview (`ci.yml`) | Deploys the pull request to `notes-fourteen-it-issue-<n>` | Preview bar: checks, demo tour, feedback, merge |
| 9 | Human | Walks the tour. Feedback, or merge | Feedback: comment `## Human feedback`, starts the agent. Merge: squash, only with green `build`, `review`, `acceptance`, `image-scan` |
| 10 | CI | Deploys `main` to production; `preview-cleanup.yml` removes the preview on close; `infra.yml` keeps the infrastructure as it should be | Push to `main` |

Paths off the main line:

| Case | What happens |
|------|--------------|
| Late conflict: a test of `main` that the delta leaves alone is red after phase 2, or `acceptance` has findings while the branch is behind `main` and does not merge with it (`git merge-tree`). A branch that is behind but merges cleanly gets a normal `## Acceptance round` that tells the agent to merge `origin/main` first | `acceptance` posts `## Acceptance conflict` and dispatches `agent.yml` with `conflict=true`. The agent changes no code, proposes an amended full delta (`## Refine` on the issue) and swaps `agent` for `refine`. After "Freigeben" the new `## Acceptance criteria` replaces the old one; the agent posts `## Acceptance reset` on the pull request and repeats phase 1 on the same branch |
| Feedback that changes approved behaviour or adds a requirement | Same path as a late conflict, started by the feedback comment instead |
| Phase 2 needs a change in tests, stages or fakes | Commit with the line `Phase: 1` at the end; the pull request is back in phase 1 |
| Phase 2 changed the checked tests | `phase.mjs` makes `acceptance` fail; counts as a round |
| Pull request from a branch that is not `agent/issue-<n>` | No phases, no criteria: `acceptance` passes at once, the review runs at once |
| Phase 1 ends without a branch or pull request | The job step "Check that phase 1 produced a pull request" of `agent.yml` is red; the idea shows "Wartet auf dich" |
| A push of the agent in a dispatched round (fix, phase 2) | It runs as `github-actions[bot]`: GitHub holds `CI`, `Review` and `Acceptance` as `action_required` until a human clicks "Approve and run workflows" (open, see the candidates in [plan.md](plan.md)) |
| Dependency update: Dependabot opens a pull request for a known vulnerability (security update) or a new version (daily; Gradle, pnpm in `frontend/`, the Docker base image, GitHub Actions) | No idea, no demo, no human. Dependabot's own runs have no secrets: `review` passes without a review, `preview` is skipped. `dependency-updates.yml` waits until the merge state is clean, i.e. all required checks of the branch protection are green (no list of its own; if a required check never runs on the branch because it was added to `main` later, it asks Dependabot once with `@dependabot rebase`); green: squash merge (any version, major too) and `ci.yml` is started on `main`, because a merge with the `GITHUB_TOKEN` starts no push workflow, so that is the deploy. Red: comment `## Dependency round <n>` and `agent.yml` with `dependency=true`: the agent keeps the new version, adapts the code on the `dependabot/*` branch and pushes. Its push starts the checks again, now with a real review and a preview. At most 3 rounds, then the pull request waits for the human |

## Labels

| Label | Meaning | Set by | Removed by |
|-------|---------|--------|------------|
| `refine` | Idea is in its chat; starts `refine.yml` | App (new idea), coding agent (late conflict, feedback that changes behaviour) | App on "Freigeben" |
| `agent` | Idea is released; starts `agent.yml` | App on "Freigeben" | Coding agent on a late conflict |

An idea is an open issue (no pull request) with one of these labels.

## Comment markers

A marker is the first line of a comment. Only comments by `OWNER`, `MEMBER` or `COLLABORATOR` start
a workflow or count as approval.

| Marker | Where | Written by | Effect |
|--------|-------|-----------|--------|
| `## Idea chat` | issue | App / human | Human's chat message; starts the refine agent while `refine` is set |
| `## Refine` | issue | Refine agent; coding agent for an amended delta | Questions or proposal with a ` ```gherkin ` block. The newest one without a later `## Idea chat` or `## Acceptance criteria` is the pending proposal |
| `## Acceptance criteria` | issue | App on "Freigeben" | The approved delta; the latest one counts, it replaces earlier ones |
| `## Acceptance checked <sha>` | pull request | `acceptance` | Phase 1 done for that commit; from here phase 2 |
| `## Acceptance round <n>` | pull request | `acceptance` | Findings; starts the coding agent. Rounds count from the last `## Acceptance reset` |
| `## Acceptance reset` | pull request | Coding agent workflow, on a re-release | Voids the checked commit and the rounds: phase 1 again |
| `## Acceptance conflict` | pull request | `acceptance` | Late conflict, see above |
| `## Smell round <n>` | pull request | `smells` (job `smell-round`) | Enforced smells with their coaching guides; starts the coding agent. Agent branches only |
| `## Review round` | pull request | Review agent | PASS or FAIL with findings |
| `## Dependency round <n>` | pull request of Dependabot | `dependency-updates.yml` | A required check failed; starts the agent with `dependency=true`. 3 at most |
| `## Human feedback` | pull request | Preview bar / human | Starts the coding agent; no round limit; only on `agent/*` branches |
| `Preview: <url>` | pull request | `ci.yml` | Link; the one comment starting with `"Preview: "` is edited in place |
| `Acceptance failed in <n> rounds...`, `The review failed in <n> rounds...` | pull request | Workflows | The pull request waits for the human |

## Checks

| Check | Job | Required by branch protection | Blocks merge button | Notes |
|-------|-----|------|------|-------|
| `build` | `ci.yml` `build` | yes | yes | `./gradlew build` (with Testcontainers) and the Node tests of `.github/acceptance`. On an agent branch in phase 1 only `./gradlew compileTestJava` (the new acceptance tests are red against the stubs), same phase test as `review`; then no jar |
| `smells` | `review.yml` `smells` | yes | yes | habit-hooks (`.github/smells.sh`, also runnable locally and by the agent) over the files that differ from `origin/main`: Java with PMD from the root, the frontend with ESLint and knip as its own project. Enforced findings in production code are red; findings in test files and smells that habit-hooks only suggests are suggestions, given to the review agent. Tools, script and `.habit-hooks/` config come from `main`. Waits for phase 2 on an agent branch; skipped (green) for Dependabot's own runs. Duplication (`jscpd`) and the comment sensor are off; the generated `frontend/src/api.d.ts` is not scanned (`files` in `frontend/.habit-hooks/config.toml`) |
| `review` | `review.yml` | yes | yes | Starts only after a green or skipped `smells`; fails without a review until phase 2 has pushed on top of the checked commit |
| `acceptance` | `acceptance.yml` `acceptance` | yes | yes | Passes for branches other than `agent/issue-<n>` |
| `preview` | `ci.yml` `preview` | no | no | Only the deploy; the preview link shows once it is green. Skipped in phase 1 (no jar) and in runs of Dependabot |
| `secret-scan` | `ci.yml` `secret-scan` | yes | yes | gitleaks over commits, description and comments |
| `image-scan` | `ci.yml` `image-scan` | yes | yes | Builds the image from the jar of `build` and scans it with Trivy (`.github/image-scan.sh`, also runnable locally): OS packages with a fix for a HIGH or CRITICAL vulnerability, and the Dockerfile. `deploy` and `preview` wait for it. Skipped (green) in phase 1 (no jar). The base image is pinned by digest in the `Dockerfile`, so the build of Fly gets the image that was scanned; Dependabot moves the digest. Accepted findings go into `.trivyignore` with a reason and an expiry date; `.github/image-scan.test.sh` (a step of the job) tests that an entry works until its expiry |

`build` also checks the links of the Markdown files offline (`.github/links.sh offline`, lychee, `.lychee.toml`): relative file links and `#anchors`. `.github/links.test.sh` tests the script against a fixture. `.devcontainer/install-lychee.sh` (pinned version and checksums) installs lychee for `build`, the nightly check and the devcontainer.

The workflow `links-nightly.yml` checks every URL of the Markdown files and the live app and the address of its JGiven report (`.github/links.sh online`, logged in; the login goes only to the host of the app) every night and opens or updates the issue "Broken links" while there are findings; it closes it when they are gone. A link that only the checker cannot reach goes into `exclude` of `.lychee.toml` with a reason. It blocks nothing and starts no agent.

The workflow `image-scan-nightly.yml` scans the pinned base image every night and opens or updates the issue "Vulnerabilities in the base image" while there are findings; it closes it when they are gone. It never blocks a deploy.

`build` also checks formatting (`check`): Spotless (google-java-format AOSP style, 4 spaces, unused imports removed, imports sorted) for Java and Prettier (`frontend/.prettierrc.json`) for `frontend/src` and its config files (`*.ts`, `*.js`, `*.json`). `./gradlew format` fixes both (`pnpm run format` only the frontend).

`build` also lints (`check`): ESLint (`frontend/eslint.config.js`: recommended rules of ESLint and typescript-eslint, plus the two classic React hooks rules) and knip (`frontend/knip.json`: unused files, exports and dependencies) for the frontend, and Error Prone for the Java code. Error Prone findings in `src/main` fail the build (`-Werror`); in `src/test` they only warn, because the acceptance tests, stages and fakes must not change in phase 2. typescript-eslint and knip need the TypeScript 6 API, so `typescript` in `frontend/package.json` is an alias of `@typescript/typescript6` and `typescript7` brings the compiler `tsc` (TypeScript 7) used by the build. `pnpm run lint` runs ESLint and knip alone.

`build` also checks types beyond the compiler (step 14), in these places:

| Check | Where | What it catches |
|-------|-------|-----------------|
| NullAway (`compileJava`, error) | Every package of `src/main` is `@NullMarked` (`package-info.java`); a value that may be null is `@Nullable` (`org.jspecify`) | A null where none is declared, a dereference of a `@Nullable`. Main code only: tests are frozen in phase 2 |
| `MissingCasesInEnumSwitch` (`compileJava`, error) | Same compile | A `switch` over an enum without a case for every value. A `default` silences it, so the review agent reads every `default` that is added. A `switch` over a sealed type is exhaustive for the compiler itself |
| `TypeSensorTest` | `./gradlew test` | The two checks above are themselves under test: snippets that must not compile are compiled with the same Error Prone checks, so a loosened flag in `build.gradle` fails a test |
| `noUncheckedIndexedAccess`, `exactOptionalPropertyTypes` (on top of `strict`) | `frontend/tsconfig.json`, `tsc --noEmit` in `pnpm run build` | An array element or an optional property used without the case that it can be missing |
| `apiTypesCheck` | `./gradlew build` after `test`, `.github/api-types.sh check` | The frontend types in `frontend/src/api.d.ts` are generated from the API: `OpenApiSpecTest` writes `build/openapi/openapi.json` (springdoc on the test classpath only; every record component is required, `@Nullable` adds `null`), `openapi-typescript` generates the file. The check fails on a difference. After a change of the API, regenerate with `./gradlew test -x frontendBuild --tests '*OpenApiSpecTest'` and `.github/api-types.sh write`, and commit the file (`-x frontendBuild`, because the frontend build fails on the old file) |
| `DomainTypesTest` | `./gradlew test`, on the compiled classes of `domain` | A class with a collection and another field (first-class collections). A `String`, number or boxed number as a field or in a public signature (wrap all primitives); a wrapper, a class whose only field is such a value, and an exception are exempt, booleans are not looked at. No list of allowed cases. The test proves its rules on sample classes |

The domain stays plain Java except for the annotations of `org.jspecify.annotations`
(`OnionArchitectureTest`). A suppression (`@SuppressWarnings` for NullAway or Error Prone,
`@ts-expect-error`, `@ts-ignore`, `as any`) is allowed with a comment that gives the reason; the
review agent judges it. `.githooks/pre-commit` runs `compileJava` for staged main Java or
`build.gradle`, and `tsc --noEmit` for staged frontend TypeScript or `tsconfig.json`; the drift
check needs the tests, so only `build` runs it.

`build` also renders the Mermaid diagrams (`check`): `diagramCheck` runs `.github/diagrams.sh`, which renders every ` ```mermaid ` block of the tracked Markdown files with mermaid-cli (`frontend/package.json`; its Chrome download is switched off in `frontend/pnpm-workspace.yaml`, it uses the Chrome of the machine, `PUPPETEER_EXECUTABLE_PATH`, or Playwright's) and fails with file, line and the parser's message. Without a browser it is skipped with a warning locally; with `CI=true` it fails. `.githooks/pre-commit` runs it over the staged `.md` files.

`build` also checks spelling (`check`): `typosCheck` (typos, English, `_typos.toml`, over the whole repository except the acceptance tests) and `spellCheckDe` (cspell with a German dictionary, `frontend/cspell.json`, over the acceptance tests and `frontend/src`). Both only report. `typos` comes from `.devcontainer/install-typos.sh` (pinned version and checksums), installed by the devcontainer, by `build` in `ci.yml` and by the coding agent in `agent.yml`; without it `typosCheck` is skipped with a warning. A correct word that is unknown goes into `words` of `cspell.json` (German) or `extend-words` of `_typos.toml` (German word in an English file). `.githooks/pre-commit` runs the same tools over the staged files.

`build` also lints Markdown (`check`): markdownlint-cli2 with the default rules except line length, inline HTML, bold labels as headings, first line a heading and table pipe spacing (`.markdownlint.jsonc`; the vendored modularity skills also skip blank lines around headings and lists, bare URLs and fence languages, in `.claude/skills/.markdownlint.jsonc`, so they stay identical to upstream). It reports only; fix by hand. `pnpm run lint:md` in `frontend/` runs it alone, and `.githooks/pre-commit` runs it when a staged file is `.md`.

Branch protection on `main`: pull request, the required checks (`build`, `review`, `acceptance`, `secret-scan`, `image-scan`, `smells`), admins exempt. The merge
button repeats the check on the exact commit, squash merge. The list of required checks is set by `infra/github.sh` (run by `infra.yml`), so a new check is added there, in the commit that introduces it, not by hand in the settings.

## Infrastructure

Nothing is set up by hand except the inputs a human gives once (secrets and the variable `FLY_ORG`, listed in the README). `infra.yml` runs on a push to `main` that changes `infra/`, `fly.toml` or the workflow, every night, every Monday night with the restore check, and on request. It only runs code of `main` (the job has `if: github.ref == 'refs/heads/main'`, so a dispatch from a branch is skipped), in the concurrency group of the deploy, and does in this order:

| Script | What it ensures |
|--------|-----------------|
| `infra/reconcile.sh` | The Fly app, the unmanaged Postgres (one machine, 1 GB volume, 512 MB RAM, snapshots kept 30 days), `DATABASE_URL`, the secrets of the app (from the GitHub secrets `APP_LOGIN_NAME`, `APP_LOGIN_PASSWORD`, `APP_GITHUB_TOKEN`, staged until the next deploy; a missing one is reported, a rotated value is not, because Fly never returns values), the DNS record and the certificate of `notes.fourteen-it.de` (asked to check after it is added), exactly one app machine |
| `infra/dns.sh` | `notes` is a `CNAME` to `notes-fourteen-it.fly.dev` at IONOS; every other record is left alone, and a record of another type on that name stops the run |
| `infra/sweep.sh` | Preview apps and preview databases without an open pull request are removed |
| `infra/github.sh` | Required checks of `main` and Dependabot security updates |
| `infra/restore-check.sh` | Monday night and on request: restores the latest snapshot of the database volume into a scratch Postgres, counts the notes, destroys it; fails if it does not work or there are no notes |

Tests: `infra/test/run.sh` (a step of `build`) runs the scripts against fake `flyctl`, `gh` and `curl` and checks the calls they make; it knows only the answers that the real tools gave, so `infra-test.yml` (weekly on `main`, and on request) builds a copy of production with `infra/test/integration.sh`, breaks it, checks the repair, restores a snapshot, creates, breaks and repairs a DNS record of the copy (every other record must stay as it was), sweeps a preview whose pull request is not open, shows that a failing cleanup is red, deploys the jar to the copy and calls its API, and removes it all. Its job has the Fly org token and the IONOS key and runs only code of `main`.

Every change a run makes, and a failed run, is written to the issue "Infrastructure drift" (opened or updated); a run that finds nothing to do closes it. `preview-up.sh`, `preview-down.sh` and `preview-name.sh` are the preview steps of `ci.yml` and `preview-cleanup.yml`; "does not exist" is the only error they ignore. `infra/lib.sh` repeats a `flyctl` call up to three times when Fly answers a valid token with a 401 "failed to get organization".

## Round limits

| What | Limit | Then |
|------|-------|------|
| Refine questions | 3 per round (the agent proposes after at most 3 rounds, never releases) | A text answer starts another round |
| `## Acceptance round` | 3, counted since the last `## Acceptance reset` | Comment, the pull request waits |
| `## Smell round` | 3 in total on the pull request, never reset | Comment, the pull request waits |
| `## Review round` | 3 in total on the pull request, never reset | Comment, the pull request waits |
| `## Dependency round` | 3 in total on the pull request | Comment, the pull request waits |
| `## Human feedback` | none | |
| Agent turns | idea 60, fix (review, acceptance, smells) 40, feedback 40, dependency 40, conflict 30, refine 20, review 30 | |

## Secrets per job

Names only. The GitHub token is the job's `github.token` with the permissions listed.

| Job | Secrets | Token permissions | Runs code of the pull request |
|-----|---------|-------------------|-------------------------------|
| `build` | none | default | yes |
| `secret-scan` | none | contents: read, pull-requests: read | no (gitleaks over commits, description and comments) |
| `image-scan` | none | contents: read | no (builds the image from the jar and the Dockerfile of the pull request, which are code of it; Trivy runs on the image, not in it) |
| `image-scan-nightly` | none | contents: read, issues: write | no (scans the base image of `main`) |
| `acceptance tests` | none | contents: read | yes (acceptance tests only), no cache |
| `acceptance` | `CLAUDE_CODE_OAUTH_TOKEN` (only in the judging step) | pull-requests: write, actions: write | no (reads files as text) |
| `smells` | none | contents: read, pull-requests: read | yes (ESLint and knip load configuration files of the pull request; tools and script from `main`) |
| `smell-round` | none | pull-requests: write, actions: write | no (no checkout; posts the text of the artifact, starts `agent.yml`) |
| `review` | `CLAUDE_CODE_OAUTH_TOKEN` | pull-requests: write, actions: write | no |
| agent `work` | `CLAUDE_CODE_OAUTH_TOKEN` | contents, pull-requests, issues: write | yes (builds and tests) |
| refine | `CLAUDE_CODE_OAUTH_TOKEN` | contents: read, issues: write | no |
| `dependency-updates` | none | contents, pull-requests, actions: write | no (`pull_request_target`, only pull requests of Dependabot in this repository; it merges, and starts `ci.yml` and `agent.yml`) |
| `deploy` | `FLY_API_TOKEN` | default | only the built jar |
| `links-nightly` | `APP_LOGIN_NAME`, `APP_LOGIN_PASSWORD` (only in the check step) | contents: read, issues: write | no (only `main`) |
| `infra-test` | `FLY_ORG_TOKEN`, `IONOS_API_KEY` | contents: read | no (only `main`) |
| `infra` | `FLY_ORG_TOKEN`, `APP_LOGIN_NAME`, `APP_LOGIN_PASSWORD`, `APP_GITHUB_TOKEN`, `IONOS_API_KEY`, `INFRA_GITHUB_TOKEN` (administration: write, only in the step of `github.sh`) | contents: read, issues: write | no (only `main`) |
| `preview` | `FLY_ORG_TOKEN`, `PREVIEW_LOGIN_NAME`, `PREVIEW_LOGIN_PASSWORD`, `PREVIEW_GITHUB_TOKEN` | pull-requests: write | only the built jar, and the scripts in `infra/` of the pull request (as the inline shell in the workflow before) |
| preview cleanup | `FLY_ORG_TOKEN` | contents: read | no (checks out the default branch for the scripts) |

The app itself holds one fine-grained GitHub token (`GITHUB_TOKEN` env), for ideas, the idea chat,
feedback and merge. Production and previews hold different tokens and logins, because a preview
runs code of a pull request. The agent job `work` also builds and tests code it wrote itself and
holds the Claude token while doing so; that stays, and the `secret-scan` is the net for what it
writes. Before the agent checks out a pull request, it checks that the branch is an `agent/*`
branch of this repository, and it checks out the commit the pull request had at that moment.
Push protection of GitHub, the hook `.githooks/pre-commit` and `secret-scan` guard the
repository, which is public.

Parallel local sessions each work in their own git worktree (`claude -w <name>`, directory
`.claude/worktrees/`, ignored by git) and deliver with `git fetch && git rebase origin/main`,
`./gradlew build` and `git push origin HEAD:main`. The hook `.githooks/pre-commit` also refuses a
commit on `main` in the main checkout while another worktree exists.

The Claude Code hook `.claude/hooks/own-work-check.sh` (`.claude/settings.json`) stops the first
`git commit` of a local session and asks it whether every staged file is its own work. The session
unstages foreign files and repeats the commit with `OWN_WORK_CHECKED=1` in front. A git hook
cannot ask the session, so this is a Claude Code hook, not part of `.githooks/`.

The hook `.githooks/pre-push` refuses a push while `origin` has commits of the branch that you do
not have; `git pull` rebases (set up by `.devcontainer/post-create.sh`).

## Scenario tags

In the proposal and in the approved delta, the tags describe a scenario against `main`.

| Tag | Meaning | Test |
|-----|---------|------|
| none | New scenario | One new test, steps word for word |
| `@ersetzt("<old title>")` | Changed scenario | The old test is replaced; the old version is shown in the idea chat |
| `@entfällt` | Removed scenario (title only) | The test is gone |
| `@manuell("<reason>")` | No automated test; the demo tour covers it | Test marked `@Pending`, annotation `@Manuell("<reason>")`; pending stage methods stay empty; `acceptance` fails a pending test without this tag and skips pending scenarios in the judging |

## Status shown in the app

| Status | When |
|--------|------|
| Refine agent works / question to the human | `refine` set, and a `refine.yml` run is / is not active |
| Coding agent works | `agent.yml` run active for the issue or its pull request |
| Review running | A required check is pending |
| Ready for demo | `build`, `review`, `acceptance` green |
| Waiting for the human | Otherwise (failed check, failed run, round limit) |
