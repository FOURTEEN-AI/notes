# Plan

## Idea

A notes app, built with an agentic software development lifecycle: AI agents do the work, a human
reviews, decides and demos. App and process both start as simple as possible and grow in small
steps.

"A complex system that works is invariably found to have evolved from a simple system that
worked." (Gall's law)

## Rules for growing

- Every step ends with something that runs in production and can be shown.
- Something is added only when the current step needs it: a tool, a layer, a test type, a
  process step. No groundwork "for later".
- A decision is written down only once it was made and its reasons are worth remembering. Until
  then this file is enough.
- The next step is chosen after the current one is done, based on what was learned.

## Step 1: write and read notes, online (done)

**Result:** a URL on Fly.io behind a login. A text field with a save button, below it all notes,
newest first. Notes survive restarts and deploys.

**Scope**

- A note is text plus a timestamp. No title, no editing, no deleting.
- Spring Boot serves a REST API (`GET`/`POST /api/notes`) and the built React app.
- PostgreSQL as unmanaged Fly Postgres. The schema is one `schema.sql` with
  `create table if not exists`, applied on start.
- One user with HTTP Basic, from environment variables.
- Tests: an API test against PostgreSQL (Testcontainers) and a unit test for the `DATABASE_URL`
  mapping.
- CI on GitHub Actions: build and test on every push and pull request; every push to `main` is
  deployed to Fly.io.
- A devcontainer with Java, Node, pnpm, Docker, GitHub CLI, flyctl and Claude Code.

**Process:** the human describes the task, an agent implements and tests it, the human reviews.
Commits go directly to `main`; CI deploys them.

**Not in this step:** editing and deleting, multiple users, migrations tool, linting and
formatting, branch protection and pull requests, preview environments, observability, a backlog
tool, ADRs.

**Done when**

- [x] Fly app, Postgres, secrets and `FLY_API_TOKEN` are set up (see README)
- [x] A push to `main` deploys without manual steps
- [x] A note written on the phone shows up on the laptop
- [x] The note is still there after the next deploy

## Step 2: an agent takes an issue to a pull request (done)

**Result:** a GitHub issue labelled `agent` becomes a pull request with a preview app. A second
agent reviews it. The human sees no code, only the demo, and merges. Proven with the issue
"delete notes".

**Scope**

- Coding agent: a GitHub Action (Claude Code, paid by the Claude subscription via
  `CLAUDE_CODE_OAUTH_TOKEN`) starts when the label `agent` is set on an issue and opens a pull
  request. It has no `workflows` permission and cannot change workflow files.
- Review agent: its own workflow with fresh context and its own instructions. It also checks that
  the change brings tests that cover its behaviour. It is a required check.
- A failed review goes back to the coding agent as a comment; the agent pushes a fix and the
  review runs again, at most 3 rounds, then the pull request waits for the human.
- Branch protection on `main`: pull request, green CI and green review required. Admins are
  exempt, so a local session can still commit directly to `main`; agents and everyone else go
  through a pull request.
- Preview app per pull request on Fly (`notes-fourteen-it-issue-<n>`, named after the issue), with its own schema in the
  existing Postgres and the same login as production. Removed when the pull request is closed.
- Build and test run without secrets. Only a separate deploy job gets the Fly org token
  (second secret, next to the production deploy token) and only handles the built jar.
- The first task is the issue "delete notes": endpoint, button and test.

**Process:** the human writes an issue and sets the label, watches the preview, merges. Agents
write the code and review it.

**Not in this step:** editing notes, linting and formatting, a migrations tool.

**Risks:** without human code review, quality rests on tests and the review agent; a missed
mistake shows only if the demo reveals it. The review loop can use up much of the subscription
limit, hence the 3 rounds.

**Done when**

- [x] Branch protection on `main` requires pull request, green CI and green review
- [x] A labelled issue produces a pull request without manual steps
- [x] The review agent blocks a pull request with a finding and the coding agent fixes it
- [x] Every pull request has a preview app, removed when the pull request closes
- [x] "Delete notes" is merged after a demo and live in production

## Step 3: from idea to merge without GitHub (done)

**Result:** the human runs the whole loop from the app. A feature idea is submitted in production,
its progress is visible there, and the new feature is demoed, commented on and merged in its
preview app. GitHub is no longer opened.

**Scope**

- GitHub stays the source of truth (issues, pull requests, labels). The app talks to the GitHub
  API; the agent and review workflows keep working as in step 2.
- Production: a form with title and description creates an issue with the label `agent`, so the
  coding agent starts right away. Below it, a list of the open issues labelled `agent`, each with
  a status derived from its pull request and checks (agent working, review running, ready for
  demo, waiting for the human) and a link to its preview app. A merged pull request closes its
  issue, which then leaves the list.
- Preview app: a bar on top with the pull request's title, the state of its checks, a comment
  field and a merge button for exactly this pull request. The deploy job passes the pull request
  number as an environment variable; without it the bar is not shown.
- Feedback: the comment is posted on the pull request and starts with `## Human feedback`.
  `agent.yml` gets an `issue_comment` trigger for this marker, and the coding agent implements
  exactly that feedback; the review then runs again. Human feedback has no round limit. The same
  comment written directly on GitHub works too.
- Merge: only when the checks `build` and `review` are green. The app checks this itself,
  because the token belongs to an admin and could bypass the branch protection.
- Access: a fine-grained personal access token for `FOURTEEN-AI/notes` only (Issues, Pull
  requests, Contents: write). A Fly secret in production, and a GitHub Actions secret that the
  preview deploy job passes to the preview apps.
- Tests: the GitHub API is faked with Spring's own test support, no new test tool.

**Process:** built in a local session and committed directly to `main`, including the workflow
changes, which the coding agent may not make.

**Not in this step:** discarding an idea from the app, notifications, a separate login for the
previews, a GitHub App or GitHub login instead of the token, ideas stored in the app's database.

**Risks:** the preview apps run code that only the review agent has read, and they hold the
token. Such code (an agent mistake, a bad dependency, a prompt injection) could read the token
and push to `main` as an admin, which CI then deploys, or merge its own pull request without a
demo. The previews also share the production login, so their code can already call the
production API. Accepted for now: only the human writes issues, so the chance is low. The fix,
if it becomes necessary, is to keep the token in production only, give the previews their own
login, and let them comment and merge through production.

**Done when**

- [x] An idea submitted in production becomes an issue and the coding agent starts
- [x] The list in production shows each idea's status and links to its preview
- [x] A comment from the preview bar makes the coding agent push a fix
- [x] The merge button is only enabled with green `build` and `review`, and merges from the
  preview
- [x] A feature went from idea to production without opening GitHub

## Step 4: a guided demo in the preview (done)

**Result:** a preview app walks the human through its change step by step. Each step says what
to do and what should happen, and highlights the element on the page. The human no longer has to
read the pull request description to know what to try.

**Scope**

- The coding agent writes the tour as a ` ```demo ` block in the pull request description: a JSON
  list of steps with `do`, `expect` and an optional CSS `selector` (format in CLAUDE.md). It keeps
  the block up to date when it fixes review findings or implements human feedback. Nothing of the
  tour lands on `main`.
- `/api/preview` returns the steps parsed from the description. A missing or broken block means
  no tour.
- The tour starts by itself on the first visit of a commit and survives reloads (browser storage,
  per deployed commit); a newer commit starts it from step 1. It moves on with "Weiter" or by
  clicking the highlighted element. An element that appears later is highlighted as soon as it
  exists; a step whose selector matches nothing is shown as text only.
- "Passt nicht" on a step fills the feedback field with the step and its expectation.
- The review fails a pull request whose block is missing, is not valid JSON, or has a selector
  that clearly does not match the code.
- Built in-house in the frontend, no tour library.

**Process:** built in a local session and committed directly to `main`, including the workflow
changes, which the coding agent may not make.

**Not in this step:** running the tour automatically in CI (e.g. Playwright), tours in production.

**Done when**

- [x] `/api/preview` returns the steps of the ` ```demo ` block
- [x] The tour starts in a preview, highlights its elements and survives a reload
- [x] The next agent issue ("reverse the sort order", #6) arrives with a tour that the human walks through
  without reading the pull request description

## Step 5: a refine agent asks back before coding (done)

**Result:** an idea is cleared up in its chat before the coding agent starts. The refine agent asks
short questions, the human answers in the chat, and the agent releases the idea when it is clear.

**Scope**

- The app creates an idea as an issue with the label `refine` instead of `agent`. The new workflow
  `refine.yml` starts the refine agent on it and on every answer.
- The agent reads the idea, the chat, the code and the docs. It asks at most 3 short questions per
  round, in a comment that starts with `## Refine`, or releases the idea with its assumptions: it
  swaps `refine` for `agent`, which starts the coding agent as before. After 3 rounds it releases
  the idea anyway. It can only read and comment; it never changes the issue text or any file.
- Each idea has its own chat in the app: the description, then the issue comments that start with
  `## Idea chat` (the human) or `## Refine` (the agent), then the preview link once the preview is
  deployed. The status stays a status ("Refine-Agent arbeitet", "Rückfrage an dich", …), not a
  message. The input is shown while the idea carries `refine`.

**Not in this step:** a button to release an idea by hand, discarding an idea, replies after the
coding agent started (that is the preview bar's feedback).

**Risks:** the idea and the chat are untrusted text for an agent that can edit labels; it has no
write access to code, and the coding agent's own limits stay as they are.

## Step 6: approved acceptance criteria come before the code (done)

**Result:** an idea leaves its refinement with Gherkin scenarios that the human has approved. The
coding agent first turns them into JGiven acceptance tests, a check proves that the tests match
the scenarios, and only then is the production code written. The JGiven report, served by the
app, is the living documentation.

**Scope**

- Refinement: after at most 3 rounds of questions the refine agent proposes the acceptance
  criteria as a ` ```gherkin ` block in German (`# language: de`) in its `## Refine` comment. The
  proposal is a delta against `main`, as far as the agent can see it from the acceptance tests:
  new scenarios have no tag, changed ones `@ersetzt("<old title>")`, removed ones are a title stub
  with `@entfällt`. A scenario that gets no acceptance test, because only the frontend shows it
  or for another reason, is tagged `@manuell("<reason>")`; the demo tour covers it.
- Approval: only the human approves; the release after 3 rounds goes away. The idea chat shows a
  button "Freigeben" and, for every changed or removed scenario, its old version from the report
  of `main`. A text answer starts another round instead. The button makes the app post a comment
  `## Acceptance criteria` with the copied block, then swap `refine` for `agent`. The scenarios
  never land in the repository.
- Acceptance tests in JGiven, port to port: the When step calls an application service,
  `NoteRepository` and `GitHub` are in-memory fakes, no Spring, no database. Stage methods are
  named in German like the steps, an exception to "English for code" that goes into CLAUDE.md.
  The scenario title is the test's title and its identity, unique across the report. No origin
  tag; the history is in git.
- A `@manuell` scenario still gets a JGiven test, marked `@Pending` and tagged with its reason, so
  the report shows it as pending and a change or removal has an old version to compare with, in
  the check and in the idea chat. A stage method that only such scenarios use is `@Pending` too.
  First example from the notes: the input field is empty after saving.
- The coding agent works in two phases. Phase 1 writes only the acceptance tests, stages, fakes
  and compiling stubs (new port methods included) and pushes. Phase 2 starts only when
  `acceptance` is green and writes the production code; the test classes, stages and fakes must
  stay unchanged against the checked commit. Needing a change there means back to phase 1.
- A new workflow `acceptance`, a required check and the only job with the decision model's key.
  It reads the latest `## Acceptance criteria` and the JGiven JSON report from `build`, and
  compares it with the report of the current `main`:
  - Deterministic: the scenarios added, changed and removed against `main` are exactly the
    approved delta, and every scenario has one test whose steps match word for word (keyword,
    order, text, parameters as placeholders). A `@manuell` scenario's test is pending with the
    approved reason, every other test is not pending, and no old test becomes pending outside the
    delta.
  - Per stage method: every stage and fake method that changed against `main` is judged in every
    scenario that uses it, not only in the delta. Pending scenarios are skipped; their steps do
    not run. The state is the scenario, the step text, the
    method's source and the fake and service methods it calls; the question is whether the method
    implements exactly this step. Haiku decides (`claude -p --model claude-haiku-5-5` with the
    existing OAuth token); on NO its reason (what differs, what to change) is the finding for the
    coding agent.
  - A failure goes back to the coding agent as a comment `## Acceptance round <n>`, at most 3
    rounds, then the pull request waits for the human.
- Late conflicts: an old acceptance test that is red after phase 2, or a delta that no longer
  fits the current `main` (a parallel pull request was merged), sends the idea back to the idea
  chat: the coding agent proposes an amended delta in a `## Refine` comment and the label goes
  back to `refine`. The new `## Acceptance criteria` replaces the previous one as a full delta, and
  phase 1 starts again. Human feedback from the preview that changes approved behaviour or adds a
  requirement the scenarios do not describe (every visible or functional change, however small)
  takes the same path; only feedback without a visible or functional effect is implemented directly; the preview bar shows the proposal and links to the idea chat in production, where it is
  released with the old versions in view.
- The review agent runs only after phase 2. Branch protection and the merge button require
  `build`, `review` and `acceptance`.
- The app serves the JGiven HTML report behind the login, in production and in every preview.
- The existing behaviour of notes gets scenarios and JGiven tests. Existing tests stay.
- At the end of the step, the process as it is then gets a short description of its own, separate
  from the history of steps in this file: who does what when, which labels, comments and checks.
  It is updated at the end of every later step, as the JGiven report is for the behaviour of the
  app.

**Process:** built in a local session and committed directly to `main`, including the workflow
changes, which the coding agent may not make.

**Not in this step:** scenarios for ideas, automated tests for `@manuell` scenarios, rewriting
the existing tests, `.feature` files.

**Risks:** the decision model judges with a probability, so a test that is too weak can still
pass; the deterministic checks only guard the wording and the delta. A hidden conflict with an
old scenario shows only after phase 2, when phase 1, `acceptance` and phase 2 have already run.
A `@manuell` scenario is checked only for its wording; whether it holds shows only in the demo.
Haiku costs the subscription limit.

**Progress:** done so far: JGiven tests of the notes (title = `@Description`, the report shows
it), the report in the jar (`/jgiven/`), proposal and the button "Freigeben" (with the old
versions of changed scenarios), the deterministic comparison of approved delta and report
(`.github/acceptance/`, tested in `ci.yml`), the workflow `acceptance` around it (latest
`## Acceptance criteria`, tests of `main` and of the pull request, the comment
`## Acceptance round <n>`, which starts the coding agent, at most 3 rounds), `acceptance` as a
required check in branch protection and for the merge button (preview bar lists it), the judgement
per stage and fake method (Haiku, with its reason), the two phases of the coding agent
(`agent.yml` prompts per phase; green `acceptance` in phase 1 posts `## Acceptance checked <sha>`
and starts phase 2; `.github/acceptance/phase.mjs` fails a phase 2 that changes the acceptance
tests against that commit, a commit with the line `Phase: 1` goes back; `review` fails until phase 2
has pushed), late conflicts (`acceptance` posts `## Acceptance conflict` when a test of `main` that
the delta leaves alone is red after phase 2, or when it has findings while the branch is behind
`main`; `agent.yml` then only proposes an amended full delta in a `## Refine` comment and swaps
`agent` for `refine`; the next release posts the new `## Acceptance criteria`, which replaces the
old one, and phase 1 repeats on the same branch after a `## Acceptance reset` comment that voids the
checked commit and the rounds; the preview bar shows a pending proposal and links to its idea
chat in production (`?idee=<n>`), the only place with the report of `main`; feedback that changes approved
behaviour takes the same path), the old versions in the idea chat (`GET /api/ideas/{n}/previous-scenarios`
reads title and steps of every `@ersetzt` and `@entfällt` scenario from the JGiven data of the
running build, which is `main` in production; a preview shows its own build's report),
pending scenarios instead of `@ui` (the tag is `@manuell("<reason>")`; the test is `@Pending` with
the annotation `@Manuell("<reason>")`, `report.mjs` reads status and reason from the JGiven JSON,
`check.mjs` compares them with the delta, `stages.mjs` skips pending scenarios; first example:
"Das Eingabefeld ist nach dem Speichern leer"), and the description of the current process in [process.md](process.md).
The first full run (issue #45, a note is limited to 280 characters) found three defects of the
checks themselves, fixed on `main` while it ran: a `Szenariogrundriss` could not match any test
(`gherkin.mjs` and `report.mjs` read one case per row of `Beispiele:`), Haiku asked for production
code in phase 1 (its question now says the production code may still be a stub), and the review
refused `github-actions[bot]` (`allowed_bots`). Two more defects outside step 6 came to light:
`preview-up.sh` set the login of a preview only when it created the app, and a coding agent that
ended without a branch left the run green. The pushes of a dispatched round run as
`github-actions[bot]` and wait for a manual "Approve and run workflows"; that and the late
feedback of the checks are in the candidates.

**Done when**

- [x] The refine agent proposes scenarios, and only the button "Freigeben" releases the idea
- [x] `acceptance` fails a test that does not implement its step (Haiku's finding with reason, PR
  #14 and #19, fixed in the next round)
- [x] `acceptance` fails a test removed outside the delta (throwaway PR #44, round 1)
- [x] Phase 2 starts only after a green `acceptance` and cannot change the checked tests (PR #14:
  `## Acceptance checked <sha>` first, then a phase 2 that changed the tests failed rounds 2 and 3)
- [x] The notes' behaviour has scenarios and tests, and the report is served in production
- [x] A `@manuell` scenario is pending in the report (the two of issue #13 and #18, `acceptance`
  green)
- [x] `acceptance` fails a test that is pending without approval (throwaway PR #44, round 1)
- [x] The current process is described apart from the history of steps
- [x] An agent issue went from approved scenarios to production, with at least one finding of
  `acceptance` on the way (issue #45, pull request #46, merged and deployed 2026-12-02: several
  findings in four rounds, `## Acceptance checked eb4cc0f`, phase 2, review `PASS`, merge in the
  preview. It needed hands: three fixes on `main` while it ran, see Progress, and a manual approval
  of the runs of every push of the agent)

## Step 7: known vulnerabilities in dependencies are found and fixed by themselves

**Result:** a vulnerable or outdated third-party dependency becomes a pull request on its own, is
merged and deployed when the checks are green, and goes to the coding agent when they are red. The
human does not have to look.

**Scope**

- Dependabot (`.github/dependabot.yml`), daily, for Gradle, pnpm (`frontend/`), the Docker base
  image and GitHub Actions: security updates (switched on in the repository settings) and version
  updates, patch and major alike. No grouping, no ignore rules. No Dependency Submission: a
  vulnerability in a version that the Spring Boot BOM manages (Tomcat, Jackson) raises no alert and
  arrives with the next Boot update, at most a day later, and only once Boot has the fix.
- Dependabot's own runs have no repository secrets. `review` passes for them without a review and
  `preview` is skipped; `build` (all tests) and `secret-scan` are the net. A push of the coding
  agent on such a branch runs as for any pull request, so its code is reviewed.
- `dependency-updates.yml` (`pull_request_target`, no code of the pull request) waits for the
  required checks (the merge state of the pull request, so branch protection decides what is
  required) and squash-merges the pull request when they are green. A required check that the
  branch never runs, because it was added to `main` later, makes it ask Dependabot once to rebase. It then starts `ci.yml`
  on `main` (`workflow_dispatch`), because a merge with the `GITHUB_TOKEN` starts no push
  workflow, and that is the deploy.
- A red required check posts `## Dependency round <n>` and starts `agent.yml` with
  `dependency=true`. The agent keeps the new version, changes only what it needs (code,
  configuration, tests that use a changed API) and pushes to the `dependabot/*` branch. No issue,
  no scenarios, no phases. At most 3 rounds, then the pull request waits for the human.

**Process:** built in a local session and committed directly to `main`, including the workflow
changes. The process itself is described in [process.md](process.md).

**Not in this step:** Dependency Submission or another scanner (OSV, Trivy) for transitive
dependencies (the OS packages of the base image come in step 8), grouped pull requests, a rule to hold back
major versions, a notice in the app.

**Risks:** with auto-merge for every version, the tests are the only guard against a changed
behaviour that they do not cover (a major update, a new Java image); a broken release of a
dependency reaches production within a day. A compromised package can reach `main` the same way,
`build` runs its code. The agent can only fix what the tests show.

**Done when**

- [x] A Dependabot pull request with green checks is merged and deployed without a human (PR #47,
  merged 2026-12-02, then `ci.yml` by `workflow_dispatch` with a green `deploy`)
- [ ] A Dependabot pull request with a red `build` is fixed by the agent and then merged
- [ ] After 3 failed rounds the pull request waits for the human with a comment

## Step 8: vulnerable OS packages and misconfigurations in the container image are caught

**Result:** an image with a known, fixable vulnerability in its OS packages, or a risky
`Dockerfile`, does not reach production or a preview.

**Scope**

- Trivy, installed by a version-pinned script with pinned checksums
  (`.devcontainer/install-trivy.sh`, like gitleaks), no third-party action. `.github/image-scan.sh`
  does the build and the scan and runs the same in CI and in the devcontainer.
- A new job `image-scan` in `ci.yml`, a required check: it builds the image from the jar of `build`
  and fails on a HIGH or CRITICAL vulnerability of an OS package that has a fix
  (`--ignore-unfixed`), and on a HIGH or CRITICAL misconfiguration of the `Dockerfile`. It needs no
  secrets. `deploy` and `preview` wait for it. Skipped, which counts as green, in phase 1 (no jar).
- Fly still builds the image on deploy (`--remote-only`), because pushing the scanned image to
  Fly's registry would put a Fly token into a job that runs code of the pull request. Instead the
  base image is pinned by digest in the `Dockerfile`, so the build gets the one that was scanned;
  the jar is the same artifact. Dependabot (docker) moves the digest.
- `.trivyignore`: accepted findings, each with a reason in a comment and an expiry date
  (`exp:`). `.github/image-scan.test.sh`, a step of `image-scan`, scans an old Alpine image with
  one fixable finding and shows that an entry lets it pass until its expiry and hides nothing else.
- `image-scan-nightly.yml`: scans the pinned base image every night, because new vulnerabilities
  appear against an unchanged image. It opens or updates one issue "Vulnerabilities in the base
  image" while there are findings and closes it when they are gone. It blocks nothing.
- `dependency-updates.yml` waits for `image-scan` too, so a Dependabot pull request that bumps the
  base image is merged only when the new image is clean.

**Process:** built in a local session and committed directly to `main`, including the workflow
changes. `image-scan` is added to the list in `infra/github.sh`, which sets the required checks of
branch protection (step 10); `dependency-updates.yml` waits for it. [process.md](process.md) is
updated.

**Not in this step:** vulnerabilities in the libraries inside the jar (Dependabot covers
direct ones), `fly.toml`, linting of workflows, scanning the image that runs on Fly after the
deploy, a `HEALTHCHECK` (Fly checks `/actuator/health` itself).

**Risks:** a new CVE with a fix can block every deploy, a hotfix included, until the base image
is bumped or an entry with an expiry is added to `.trivyignore`. A pull request that changes the
`Dockerfile` is built by CI, which is code of the pull request. The scanned base image is the one
of the digest; a change of the `Dockerfile` that installs more packages is scanned as well.

**Done when**

- [x] A fixable HIGH or CRITICAL vulnerability in the image fails `image-scan` and blocks the deploy
- [x] A risky `Dockerfile` fails `image-scan`
- [x] An entry in `.trivyignore` lets a finding pass until its expiry (`image-scan.test.sh`)
- [x] The nightly scan opens an issue on a finding and closes it when it is gone

## Step 9: code smells are found before the review, and coached away

**Result:** a pull request whose code has structural smells (a function that is too long or too
complex, too many parameters, dead code, ...) does not reach the review. The coding agent gets the
coaching guide for each smell instead of a bare number, because a bare metric invites gaming it.

**Scope**

- [habit-hooks](https://github.com/habit-hooks/habit-hooks) with its plugins `java` (PMD),
  `typescript` (ESLint, knip) and `generic`, run by `.github/smells.sh` over the files that the
  branch changed against `origin/main`. No snooze file: existing smells are no backlog, they count
  when a pull request touches the file. Java from the repository root, the frontend as a project of
  its own (`frontend/.habit-hooks/config.toml`, its `node_modules`). Defaults for every smell; a
  smell is tuned with `[smells.<name>]` only once a real pull request shows the noise. The sensors
  `jscpd` (duplication) and `comment` (needs ts-morph) are off: they need npm packages nothing else
  uses, and both only suggest.
- Findings in production code that habit-hooks enforces fail the check. Everything else is a
  suggestion: all findings in test files (acceptance tests, stages and fakes cannot change in phase
  2) and the smells that habit-hooks only suggests.
- A job `smells` in `review.yml`, a required check, and `review` needs it: the review starts only
  after a green smell check. On an agent branch it waits for phase 2 like `review`. Dependabot's
  own runs skip it. The job has a read-only token and no secret, because the tools load
  configuration files of the pull request.
- An enforced smell on an agent branch is posted as `## Smell round <n>` with the coaching guides
  and starts the coding agent like a review round; 3 rounds in total, then the pull request waits
  for the human. The suggestions are given to the review agent, which may mention those that point
  at a real weakness; it fails only for its own criteria.
- The coding agent runs `smells` itself before it pushes production code (phase 2, fixes,
  feedback), so most rounds never reach CI. Its prompt says to fix the cause, not the metric.
- Tools and configuration come from `main`, not from the branch, so a pull request cannot loosen
  its own check: `.devcontainer/install-habit-hooks.sh` (uv, PMD with pinned checksums, the Python
  packages by the hashes of `habit-hooks-requirements.txt`), the same script in CI, for the agent
  and in the devcontainer.

**Process:** built in a local session and committed directly to `main`, including the workflow
changes. `smells` is added to the list in `infra/github.sh`, which sets the required checks of
branch protection (step 10). [process.md](process.md) is updated.

**Not in this step:** duplication and comment smells, tuning thresholds, snoozing, `smells` in the
app's check list of the preview bar, a smell check for Dependabot pull requests.

**Risks:** the thresholds are those of habit-hooks, not tuned to this code, so the first pull
requests may be told to refactor more than they changed. A guide followed to the letter can still
produce a worse design; the review agent reads the result. Another tool in the loop spends
agent turns and one more required check can block a deploy. The code of habit-hooks and PMD runs
on code of the pull request; the pins and hashes guard against a replaced release.

**Done when**

- [ ] An enforced smell in a pull request fails `smells`, and `review` does not start
- [ ] The coding agent fixes it after `## Smell round <n>` and the review then runs
- [ ] A finding in a test file is only a suggestion and reaches the review agent
- [ ] After 3 failed rounds the pull request waits for the human with a comment
- [ ] Dependabot pull requests are not blocked by `smells`

## Step 10: the infrastructure is built, kept and repaired by code, without a manual step

**Result:** a Fly org token, the IONOS key and the secrets are the only things a human provides,
once. From them, a run of one workflow builds production from nothing (app, Postgres, secrets,
certificate), and every night it finds and repairs what drifted. No command of the README is typed
by hand any more.

**Scope**

- No Terraform or similar: `flyctl` and `gh` in idempotent shell scripts under `infra/`, each step
  "ensure X", safe to run again. `fly.toml` stays the truth for the app; the scripts hold what it
  cannot (cluster size, volume, memory, machine count).
- `infra/reconcile.sh`, in this order:
  1. the app exists, in the right org and region;
  2. the Postgres cluster exists (1 machine, `shared-cpu-1x`, 1 GB volume) and has 512 MB of RAM,
     which replaces `fly machine update` in the README;
  3. the app is attached (`DATABASE_URL`) and holds its secrets, taken from GitHub Actions
     secrets and set with `--stage`; GitHub is the one place a secret is changed, a rotation is
     the next run;
  4. the DNS record and the certificate: `infra/dns.sh` makes sure that `notes` is a `CNAME` to
     `notes-fourteen-it.fly.dev` at IONOS (hosting DNS API, `https://api.hosting.ionos.com/dns`, key
     in the header `X-API-Key`, secret `IONOS_API_KEY`; it reads the zone, creates or updates only
     that one record, and leaves every other record alone). Then the certificate for
     `notes.fourteen-it.de` is added and checked;
  5. exactly one app machine: extra ones (a deploy with `--ha=false` creates one, so they are
     drift) are destroyed;
  6. the volume of the database keeps its daily snapshots for 30 days (`--snapshot-retention 30`,
     the default is 5).
- `infra/preview-up.sh` and `infra/preview-down.sh` replace the inline shell in `ci.yml` and
  `preview-cleanup.yml`. Same behaviour, but "not found" is the only error that is ignored (no
  `|| true` over everything), so a failed cleanup is red.
- `infra/restore-check.sh`, weekly in `infra.yml`: creates a scratch Postgres from the latest
  snapshot of the database volume, counts the notes, destroys it and fails if the restore does not
  work or the table is empty. A backup that was never restored is only a hope.
- `infra/sweep.sh`: previews whose pull request is closed and databases without an app are
  removed; found by comparing `flyctl apps list` and the databases with the open pull requests.
- `infra.yml`: runs `reconcile.sh` and `sweep.sh` on a push to `main` that changes `infra/` or
  `fly.toml`, every night, and by hand. Only on `main`, never on code of a pull request. Like the
  nightly image scan it opens or updates one issue "Infrastructure drift" while it repaired or
  could not repair something, and closes it when a run finds nothing to do.
- `infra/github.sh`, run by the same workflow: the required checks of the branch protection and the
  Dependabot security updates are set from a list in the script, so a new check is added in the
  commit that introduces it. This replaces the "before the push, add the check" rule of steps 8 and
  9.
- Tests of the scripts, two levels. `infra/test/run.sh` runs them against fake `flyctl`, `gh` and
  `curl` (canned answers, a log of the calls): idempotence, repair of memory and machines, a
  missing secret and a wrong snapshot retention (both reported), the sweep, the required checks,
  the DNS cases, a failing tool, no secret in the output. No secrets and no network, a step of
  `build`. `infra/test/integration.sh` (`infra-test.yml`, weekly and on request, only on `main`)
  builds a copy of production, breaks it, lets `reconcile.sh` repair it, restores a snapshot,
  creates, breaks and repairs a DNS record of the copy (the other records must stay as they were),
  sweeps a preview whose pull request is not open, shows that a cleanup with a failing database
  step is red, deploys the jar to the copy and calls its API; it removes everything, also after a
  failure and leftovers of an earlier run. `sweep.sh`, `preview-up.sh` and `preview-down.sh` take
  `BASE` (default production), so the test can sweep a copy and never production.
- A change that cannot be seen is not drift: Fly never returns the value of a secret, so
  `reconcile.sh` reports a missing secret but sets all of them on every run, and a rotation is the
  next run without a report.
- The Fly API sometimes answers a valid token with `401 failed to get organization`. `infra/lib.sh`
  wraps `flyctl` and repeats a call that failed with exactly that, three times at most (every
  step is "ensure X", so a repeat is safe); any other failure stops at once.
- `infra.yml` has `if: github.ref == 'refs/heads/main'`, because `workflow_dispatch` can start it on
  any branch, and its job holds the org token and the administration token.
- The README keeps only the inputs a human gives (Fly token, IONOS key, secrets) and how to
  start `infra.yml`. `setup-flyctl` is pinned to the release `1.6` instead of `@master`; Dependabot moves it.
- The scripts take the app name and org as parameters, so a copy can be built next to production
  for the test below.

**Process:** built in a local session and committed directly to `main`, including the workflow.
`infra.yml` is the only job that holds an org-wide Fly token and a GitHub token with
administration rights, because it runs only code of `main`. [process.md](process.md) (checks,
secrets per job) is updated, and the manual steps in the rules for growing and in the
steps 8 and 9 notes are removed.

**Decision, backups:** the volume snapshots of Fly (daily, same account and provider) with 30 days
of retention and a weekly restore check. Against it: a snapshot is crash-consistent, not a
point-in-time backup (up to a day of notes can be lost), Fly itself calls it a safety net, and a
lost Fly account takes the snapshots with it. The alternative, a nightly `pg_dump` to storage
elsewhere, covers all three, but needs a storage account, one more secret and a way into the
database from the job, and the dump holds all notes. For a notes app whose data a human can
retype, the snapshots plus a proven restore are enough for now; a dump elsewhere is the next
candidate once the notes matter more.

**Not in this step:** Terraform or OpenTofu, a `pg_dump` to another provider, point-in-time
recovery, monitoring and alerts beyond the issue, a second environment, moving away from unmanaged
Postgres.

**Risks:** the IONOS key is not scoped to one record, and as far as I know not to one zone either: it can change every DNS record of the account, mail included. It is a secret of `infra.yml` only, which runs code of `main`. The details of the IONOS API (zone id lookup, `POST` and `PUT` on single records) and of restoring a Postgres from a snapshot (`fly postgres create --snapshot-id`) are known from secondary sources and are verified with the first run. A script that repairs can also destroy: the machine and sweep steps must delete only
what carries the expected names, and `reconcile.sh` never touches the database content. The
GitHub token with administration rights can change the branch protection; if it leaks, so does
that. The preview scripts are files of the pull request and run with the org token of the preview
job, as the inline shell does today; the trust is the same, not larger. A wrong list in `github.sh`
can lock `main` behind a check that does not exist. There is no state file: what is not in a script
is not known, so the scripts only ever see what they ask for.

**Done when**

- [x] `reconcile.sh` against a fresh name in the same org builds a working app with database,
  secrets and certificate, and a deploy on it shows the app, with no other command (steps 1 and
  7 of `integration.sh`, `infra-test.yml` run 47154489996, 2026-12-03)
- [x] A second run changes nothing and exits green
- [ ] A hand-made change (a second machine, a deleted secret, a wrong memory size) is repaired by
  the next run and reported in the drift issue (repair and report line proven on the copy, step 3
  of `integration.sh`; open: no production run has found drift yet, so the opening of the issue has
  not run for real, and a deleted secret is tested only against the fakes)
- [x] A missing or wrong `notes` record at IONOS is set by the run; the other records are untouched
  (step 5 of `integration.sh`, SOA serial excluded because IONOS raises it on every change)
- [x] `restore-check.sh` restores the latest snapshot into a scratch database and removes it again
- [x] A closed pull request whose preview was not removed is swept the same night (step 6 of
  `integration.sh`, against a copy)
- [x] A failed preview cleanup is red instead of silent (step 6 of `integration.sh`)
- [ ] A new required check is set by the commit that adds it to `github.sh` (the fakes prove the
  call; open until a commit that adds a real check goes through `infra.yml`)
- [x] The README has no setup command left that a human types (inputs only)

## Step 11: typos in the repository are caught before they are committed

**Result:** a typo in code, comments, docs or German UI texts fails the build, the pre-commit hook
and CI, with file and line. Nobody has to find them by reading.

**Scope**

- English: [typos](https://github.com/crate-ci/typos), config `_typos.toml`, over the whole
  repository except the acceptance tests and the lock file. Installed by the pinned and
  checksummed `.devcontainer/install-typos.sh` (like gitleaks and Trivy).
- German: cspell with `@cspell/dict-de-de` (`frontend/cspell.json`, `pnpm run spell`) over the
  German files: the acceptance tests and the TypeScript sources of the frontend (UI texts).
  Compound words are allowed.
- Words that are correct but unknown go into `words` of `cspell.json` (German) or
  `extend-words` of `_typos.toml` (German words in English files, such as the scenarios quoted in
  the docs). No inline ignores.
- Gradle tasks `typosCheck` and `spellCheckDe`, steps of `check`, so of `./gradlew build`. They
  only report; `./gradlew format` does not touch typos. Without the `typos` binary `typosCheck`
  is skipped with a warning (CI installs it and is the hard gate).
- `.githooks/pre-commit` checks the staged files (typos, and cspell for the German ones).
- `ci.yml` `build` and the coding agent in `agent.yml` install typos before `./gradlew build`.
  No new required check: the spell check is part of `build`.
- The first run found no real typo; the German words it flagged are in the two word lists.

**Process:** built in a local session and committed directly to `main`. [process.md](process.md)
and the build notes in `CLAUDE.md` are updated.

**Decision, two tools:** typos is fast and quiet on identifiers but knows only English; cspell
knows German but its dictionary has gaps (lower-case plurals such as `notizen` after splitting an
identifier) and needs a word list. LanguageTool would check grammar too, but is a heavy Java
service and noisy on code. Using cspell for everything was rejected: too noisy on English code.

**Not in this step:** automatic fixing, grammar checks, spell checking the commit messages or the
texts users type into the app, a check of the pull request text.

**Risks:** a German word that the dictionary lacks fails the build until it is added to the list,
for agents too (they can edit the lists). Words in `extend-words` hide the same word as an
English typo.

**Done when**

- [x] `./gradlew build` fails on a typo in English and in German text, and passes without
- [x] The pre-commit hook refuses a commit with a typo in a staged file
- [ ] CI `build` fails on a typo in a pull request
- [x] `process.md` and `CLAUDE.md` describe where the check runs

## Step 12: broken links in the documentation and in the app are found

**Result:** a link that no longer works, in a Markdown file or in the live app and its test
report, shows up in one issue the next morning. A broken relative link or anchor does not even
reach `main`.

**Scope**

- [lychee](https://github.com/lycheeverse/lychee), installed by a version-pinned script with
  pinned checksums (`.devcontainer/install-lychee.sh`, like gitleaks and Trivy), no third-party
  action. `.github/links.sh` runs it the same in CI and in the devcontainer; configuration in
  `.lychee.toml`.
- `links.sh offline`, a step of `build` and so no new required check: relative file links and
  `#anchors` of every Markdown file, no network, no secret.
- `links-nightly.yml`, every night and on request, only code of `main`: `links.sh online` checks
  every URL of the Markdown files and the live app (the links of `https://notes.fourteen-it.de/`,
  and the address of the JGiven report; its pages are an Angular template whose `{{...}}` links
  are no links), logged in with `APP_LOGIN_NAME` and `APP_LOGIN_PASSWORD`. The login is a basic
  auth of lychee that is sent only to the host of the app, never to a link found on its pages.
  Like the nightly image scan it opens or updates one issue "Broken links" with the report (file,
  line, status) while there are findings and closes it when they are gone. It blocks nothing and
  starts no agent.
- A link is a finding as soon as it is broken after lychee's retries. No second night of grace.
  A link that only the checker cannot reach (a bot block, a login) goes into `exclude` in
  `.lychee.toml` with the reason in a comment above it.
- Test: `.github/links.test.sh` (a step of `build`) builds a fixture with working and dead file
  links, anchors and URLs and a local app with a login; the script must report exactly the dead
  ones and must not send the login to another host.

**Process:** built in a local session and committed directly to `main`, including the workflow.
[process.md](process.md) is updated.

**Not in this step:** who fixes a reported link (the issue carries no label; a human decides, an
agent for it is a candidate for later), links inside the notes that users save, crawling the pages
of the live app beyond its start page, and the content of the report (the app is a single page whose
links appear only in the browser, and lychee checks the links of a page, not the pages behind
them), an offline check of links in code comments.

**Risks:** external sites block bots or rate-limit, so the issue may name links that work in a
browser; each such link costs one `exclude` entry. The nightly job holds the app's login and runs
lychee over the Markdown files of `main`, so a link there makes a request with a header of lychee
only to the app's host. Anchor checks cover Markdown headings; a hand-written `id` in HTML is
unknown to lychee.

**Done when**

- [x] `links.test.sh` shows that the script reports exactly the dead file links, anchors and URLs
- [x] A dead relative link or anchor fails `build`
- [x] A dead external URL in a Markdown file opens the issue "Broken links" in the next night
- [x] The nightly run reaches the live app and the address of the report with the login
- [x] The issue is closed by the first run without findings

## Step 13: diagrams in the docs must render

**Result:** a Mermaid diagram in a Markdown file that does not render fails the build, the
pre-commit hook and CI, with file, line and the parser's message.

**Scope**

- `.github/diagrams.sh` renders every ` ```mermaid ` block of the tracked `*.md` with mermaid-cli
  (`@mermaid-js/mermaid-cli`, pinned by the lock file) and the Chrome of the machine; the Chrome
  download of puppeteer is off (`frontend/pnpm-workspace.yaml`).
- Gradle task `diagramCheck`, a step of `check`. Without a browser it is skipped with a warning;
  with `CI=true` it fails. `.githooks/pre-commit` checks the staged `.md` files.
- First diagram: the way from idea to merge in [process.md](process.md).

**Process:** built in a local session. [process.md](process.md) and `CLAUDE.md` are updated.

**Not in this step:** PlantUML or Graphviz, rendered images in the repository, diagrams outside
Markdown, a separate required check (it is part of `build`).

**Risks:** Chrome makes `build` slower and one more thing that can fail on a runner; the render
needs the Mermaid version of the lock file, so a Mermaid update can break an old diagram.

**Done when**

- [x] `./gradlew build` fails on a Mermaid block that does not render, and passes without
- [x] CI `build` fails on it in a pull request (PR #34, throwaway)
- [x] `process.md` and `CLAUDE.md` describe where the check runs

## Step 14: illegal states are a compile error, in the backend and in the frontend

**Result:** an invariant of the domain that a type can carry is carried by one: a null where none
is allowed, a missing `case` after a new status, an id mixed up with another number, and a blank
note text do not compile, or cannot be built. The error names the unmet obligation, so the coding
agent can fix it by itself.

**Scope**

- Reading of "type-driven design": rich Java types and a stricter compiler, not a proof language
  (Idris, F* and Agda cannot compile this stack). The sensor is extrinsic, because the rules of
  the type system are not ours.
- Backend sensor, inside `compileJava` and so inside `./gradlew build`: NullAway on
  `de.fourteen.notes` (packages are `@NullMarked`), and Error Prone checks as errors for a
  non-exhaustive `switch` over an enum (a sealed type is exhaustive for the compiler itself). Main
  code only: acceptance tests, stages and fakes are frozen in phase 2, so a finding there could
  not be fixed. The domain stays plain Java except for the nullness annotations of
  `org.jspecify.annotations`; `OnionArchitectureTest` allows exactly that import.
- Frontend sensor: `noUncheckedIndexedAccess` and `exactOptionalPropertyTypes` on top of `strict`.
  API types are generated, not written by hand: a test makes MockMvc write `openapi.json` into the
  build directory (springdoc, no endpoint in production), `openapi-typescript` turns it into
  `frontend/src/api.d.ts`, which is committed. `build` regenerates it and fails on a difference
  (`apiTypesCheck`, `.github/api-types.sh`). Every component of a record is required, and one
  marked `@Nullable` may be `null` (a customizer of the test, so what NullAway knows reaches the
  frontend). Where Java has an enum, the response type is a union of its values. A sealed type
  stays in the domain; the web layer maps it to the plain shape the frontend reads. The frontend
  types come from the response records of the web layer, not from the domain. The generated file
  is left out of the frontend smell scan (nobody writes it, so no smell can be fixed in it).
- Two rules of object calisthenics guide the refactoring and are checked mechanically (below):
  wrap all primitives and strings that carry domain meaning (`NoteText`, `NoteId`, issue and pull
  request numbers, a state enum instead of the string `"open"`), and first-class collections (a
  class with a collection has no other field). The other seven rules are not adopted; two of them
  (two fields, no getters) fight Java records and Jackson.
- Three vertical slices, each its own pull request with its own demo:
  1. the idea and pull request model: `PullRequest.state` becomes an enum, the nullable
     `previewUrl` and the flag `previewReady` become a sealed `IdeaPreview` (none, deploying,
     ready), `IdeaStatus.of` takes checks that always exist and a released idea without a pull
     request has its own method, `Scenario` gets a first-class collection of steps. No code
     switched over `IdeaStatus`, so the exhaustive switch shows only in the web layer, over the
     sealed type;
  2. notes: `NoteText` (not blank; the text is kept as written, and there is no length limit,
     because the API behaves as before) and `NoteId` replace `String` and `long`; the validation
     moves from `NoteService` into the type;
  3. the rest of `domain`: every remaining `String`, `int`, `long` or `double` gets a wrapper,
     split by area into four pull requests, in this order (the collections rule is switched on
     in slice 1):
     1. 3a, identity and GitHub references (`Issue`, `PullRequest`, the `GitHub` port):
        `IssueNumber`, `PullRequestNumber`, `Branch`, `CommitSha`, `Url`. GitHub counts issues
        and pull requests together, and a comment or the title of a workflow run names one by
        that number without saying which, so a `ThreadNumber` is the number of either, and the
        workflow runs come back as `ActiveRuns` instead of a set of numbers. It removes the
        mix-up of an issue number with a pull request number, and 3b and 3c build on its types;
     2. 3b, idea and chat texts (`Idea`, `Comment`, `ChatMessage`): `IdeaTitle` and
        `ChatText` (never blank), `IdeaDescription`, `PullRequestTitle`, `PullRequestBody`,
        `CommentBody`, and `ChatAuthor` as an enum instead of the strings "me" and "agent"
        (`ME` and `AGENT` in the API);
     3. 3c, acceptance and demo (`Scenario`, `ScenarioReport`, `AcceptanceCriteria`,
        `DemoStep`): `ScenarioTitle`, `Step`, `Gherkin`, and `DemoText` and `CssSelector` for a
        demo step. The demo block is read into a record of the application layer first, so the
        domain types need no JSON annotation;
     4. 3d, the primitives rule: wraps what is left and switches the rule on.
     3b and 3c do not depend on each other but run one after the other, one `agent` issue at a
     time. The local session built 3b and 3c in one commit, because `AcceptanceCriteria` is in
     both.
- Enforcement of the two rules, a reflection test over the compiled classes of `domain` (no new
  tool; the existing `OnionArchitectureTest` reads imports and could not see types). Neither rule
  has a list of allowed cases:
  - Collections: a class (a record: its components) with a field of type `Collection`, `Map` or
    array has no other field.
  - Primitives: no field and no public constructor or method (parameter or return type) of a
    class of `domain`, nested classes included, uses `String`, a number type or their boxed types.
    Two kinds of class are exempt by what they are, not by a list: a wrapper, a class whose only
    field is such a value (the boundary where a raw value enters and leaves the domain), and an
    exception, whose message is for people. Booleans are not wrapped, they are answers. What
    `Object` and an enum add (`toString`, `values`, ...) is not looked at. The test also proves
    its rules on sample classes, and that it finds the real classes.
- The reflection test is part of `./gradlew build`, so the coding agent runs it before every push
  and CI `build` is the hard gate; there is no extra required check. It is not an acceptance
  test, so phase 2 may change it, which is why the review agent also reads it: its instructions
  fail a pull request that loosens one of the two rules or weakens a compiler flag, and the coding
  agent's prompt names the two rules and says to wrap the value or fix the type instead of
  adding a suppression.
- A negative compile test (`TypeSensorTest`): snippets that must not compile (a null return, a
  dereference of a `@Nullable`, a `switch` without a `case` for a new enum value) are compiled
  in the test with Error Prone and the same checks, and a clean snippet must compile. The sensor
  itself is under test, like `links.test.sh` for the link check.
- `.githooks/pre-commit` runs `compileJava` when staged files are main Java or `build.gradle`,
  and `tsc --noEmit` when they are frontend TypeScript or its `tsconfig`. The drift check of
  `api.d.ts` needs the tests (Docker), so only `build` and CI run it.
- A suppression (`@SuppressWarnings` for NullAway or Error Prone, `@ts-expect-error`,
  `@ts-ignore`, `as any`) is allowed with a comment that gives the reason. The review agent
  judges it and its instructions say so.

**Process:** built in a local session and committed directly to `main`: it changes `build.gradle`,
the `tsconfig` and the hook. The slices after the sensor may be agent issues. [process.md](process.md)
and `CLAUDE.md` (build, hook, the two rules) are updated.

**Decision, enforcement of the two rules:** a reflection test over the domain, not ArchUnit and not a
PMD rule: it needs no new dependency and no snooze file of habit-hooks (step 9 refused one). Not
chosen: a list of allowed exceptions or of today's violations (a backlog that an agent can extend,
which is the thing step 9 refused), a ban that leaves out free text such as a title or a body (the
rule would need a judgement that a test cannot make), and the review agent alone (a check that
only an agent reads drifts). The two exemptions (wrapper, exception) follow from the structure of
a class, so an agent cannot widen them by adding a name.

**Not in this step:** Idris, F* or Agda, the Checker Framework, NullAway on test code, a
mechanical ban on suppressions, a separate required check (it is part of `build`), the other seven
rules of object calisthenics, wrapping in `application`, `web` and `infrastructure`, a generator
for the Java side from the frontend.

**Risks:** NullAway reports at every place that handles a framework-created object (Spring, JDBC,
Jackson); some `@Nullable` and suppressions will be needed and are the first thing an agent
reaches for to make the error go away. The review agent is the only guard against that, and the
test and the configuration are files an agent can edit, so the diff must show them.
Wrapper types add code and make JSON mapping explicit (`@JsonValue`, `@JsonCreator`); without an
exception every title and body gets a wrapper too, which is noisy and may produce types that only
hold a value. The primitives rule can be green only when the whole domain is wrapped, so it is
switched on only in 3d; until then 3a to 3c run without it and only the review agent guards
against a new unwrapped primitive. Each part touches every ring for its own types. The
generated spec depends on the springdoc version; an update can change `api.d.ts` and then fails
the drift check on purpose. A change of the API makes the frontend build fail on the old
`api.d.ts`, and the tests that write the new description need the frontend build, so the file is
regenerated with `./gradlew test -x frontendBuild --tests '*OpenApiSpecTest'` and
`.github/api-types.sh write`; the failure message says so. A `default` branch in a `switch` over
an enum silences the missing-case check, so adding one is something the review agent has to
read. Jackson and `@Value` can put a null where the Java type says none, which NullAway cannot
see; the generated types showed three such fields (`expect`, `selector`, `deployedSha`).

**Done when**

- [x] A null where none is declared and a `switch` without a `case` for an enum value each fail
  `./gradlew build`, shown by the negative compile test and in CI by a pull request (PR #42,
  throwaway, closed)
- [x] A changed API type that the frontend uses fails the frontend compile until `api.d.ts` is
  regenerated
- [x] A class with a collection and another field fails the reflection test (slice 1 on)
- [x] A `String` or `int` in a field or public signature of the domain, outside a wrapper, fails
  the reflection test (slice 3 on)
- [x] Slice 1: the idea and pull request model has no `String` state, no nullable `Checks` and no
  nullable preview address, and `Scenario` holds a first-class collection
- [x] Slice 2: a blank note text cannot be built, and the API still behaves as before
- [x] Slice 3a: an issue number and a pull request number are different types
- [x] Slice 3b: idea title, description and comment text are wrapped
- [x] Slice 3c: scenarios, steps and demo steps are wrapped, and the tour still loads
- [x] Slice 3d: the domain has no unwrapped `String`, `int`, `long` or `double`
- [x] `process.md` and `CLAUDE.md` describe where each check runs and the two rules

## Step 15: documents are checked against a schema that someone else owns or that is declared

**Result:** a payload or a config file that violates a declared JSON Schema or OpenAPI definition
fails the build with the failing field and the rule, so the coding agent can fix it by itself. The
four places, in this order: the answers that the infra tests fake for IONOS, the fake of the
GitHub API, the JSON that agents write for our own code, and the config files of tools.

**Scope**

- Reading: the sensor is a validator (ajv, run by Node scripts like those in `.github/acceptance/`)
  against a schema that is not derived from the code it checks. Where the owner of an API publishes
  a description (IONOS, GitHub), it is vendored; where nobody does (our own JSON), we declare it. A
  new dependency is `ajv` only, in `frontend/`'s `node_modules` like the other Node tools.
- Vendored schemas live in `schemas/`, each with its source URL and version in a header file
  and the checksum of the download; a refresh is a deliberate commit. Dependabot does not see
  them.
- Shared runner `.github/schemas/validate.mjs`: takes a schema, a document and, for OpenAPI, the
  path, method and status; prints `file: /json/pointer: rule` per violation, exit code 1. Its own
  test (`validate.test.mjs`, a step of `build`) has a valid and an invalid document per case.
- All checks are steps of `./gradlew build` and `.githooks/pre-commit` for the staged files they
  cover. No new required check.

1. **Infra fakes against IONOS.** The requests and canned answers of the `curl` stub in
   `infra/test/stubs` for the DNS API are checked against the vendored IONOS description: the call
   `infra/dns.sh` sends and the zone and record answers the stub returns must fit method, path,
   parameters and the schema of body and response. The stub logs its calls; `infra/test/run.sh`
   hands the log and the canned files to the validator. This closes the risk of step 10 that the
   IONOS details come from secondary sources. The fakes of `flyctl` and `gh` print CLI output, which
   has no published schema, so they are not covered (see Risks).
2. **The GitHub fake against GitHub.** The answers that the `GitHub` port's fake and
   `GitHubApiTest` return (issue, pull request, comment, check run, labels) are checked against the
   vendored OpenAPI description of the GitHub REST API, only the operations that `GitHubClient`
   calls. The reverse is checked too: the requests `GitHubClient` sends in the test fit the
   request schema. A field that the fake invents, or leaves out although the schema requires it,
   fails the test.
3. **Our own JSON.** One JSON Schema each, in `schemas/`: the demo block (`do`, `expect`,
   optional `selector`; the format of CLAUDE.md), and the data that `.github/acceptance/` passes
   around (the approved delta of `criteria.mjs`, the report of `report.mjs`). The producer's output
   and the consumer's input are checked against the same file: `PreviewService` keeps its parsing
   (a broken block means no tour), but a test feeds it the schema's valid and invalid examples; the
   review agent's instruction "block is valid JSON" becomes "`validate.mjs` passes on the block" and
   it runs the script. The agent runs the script on its description before it pushes.
4. **Config files against SchemaStore.** `dependabot.yml`, the workflows (`.github/workflows/`), `tsconfig.json`,
   `knip.json`, `cspell.json` and `package.json` against the schemas of
   [SchemaStore](https://www.schemastore.org/), vendored. `fly.toml` has none and is left out.
   Failing files are named with the pointer and rule.

**Process:** built in a local session and committed directly to `main`, in four commits in the order
above, each one useful alone. [process.md](process.md) and `CLAUDE.md` (build, hook, `schemas/`)
are updated.

**Decision, vendoring:** the schema is a file of the repository, not downloaded at build time.
Not chosen: fetching on each run (the build would fail on someone else's outage, and a changed
schema would change the result without a commit), and a live call of the real API in tests (needs
secrets and the network). The price is a stale copy.

**Not in this step:** a hand-written OpenAPI of the notes API and a contract test for it (its
only consumer is the frontend in the same deploy; the spec that step 14 generates is not validated
here, apart from a Spectral lint if it comes free), schemas for the output of `flyctl` and `gh`,
validating `fly.toml`, generating code from a spec, Spectral rule sets of our own.

**Risks:** a vendored description can be older than the live API, and OpenAPI 3.0 schemas are not
plain JSON Schema (`nullable`), so the runner may need a conversion; the version of the IONOS
description is known only after the first run. The published IONOS and GitHub descriptions are
sometimes wrong or stricter than the real service, and each such case costs an exception that the
agent can also add. The CLI fakes stay unchecked, so part of the infra drift risk remains. A schema
of our own that an agent can edit with the code it checks is weaker than one of a third party; the
review agent reads every diff of `schemas/`.

**Done when**

- [ ] A request or answer of the IONOS stub that the vendored description does not allow fails
  `./gradlew build` with pointer and rule
- [ ] A field that the GitHub fake invents, or leaves out although required, fails the build
- [ ] A `demo` block without `do` fails `validate.mjs`, and the review agent runs it
- [ ] A violating acceptance delta or report fails the build
- [ ] A wrong key in a workflow file or `dependabot.yml` fails `./gradlew build` and the
  pre-commit hook
- [ ] `process.md` and `CLAUDE.md` describe where each check runs and what `schemas/` holds

## Step 16: insecure workflow configuration is caught before it is merged

**Result:** a GitHub Actions workflow with a known insecure setting (too broad token permissions,
a script injection, a risky trigger) fails the build, the pre-commit hook and CI, with file, rule
and the fix. The sensor is extrinsic: the rules are the security best practices of Checkov, not
ours.

**Scope**

- No Terraform. The infrastructure is `flyctl` scripts and `fly.toml` (step 10), which Checkov and
  tfsec cannot read, and adopting Terraform only to have something to scan would reopen step 10's
  "no state file" decision. tfsec is out as well (Terraform only, folded into Trivy). What has a
  security surface and a scanner is the workflows in `.github/workflows`.
- [Checkov](https://github.com/bridgecrewio/checkov), framework `github_actions` only. The
  `Dockerfile` stays with Trivy (step 8), secrets with gitleaks.
- `.devcontainer/install-checkov.sh`: uv and `checkov-requirements.txt` with pip hashes, like
  habit-hooks. The same script in CI, in the devcontainer and for the coding agent.
- `.github/iac.sh` runs it over the workflows, configuration in `.checkov.yaml`. Gradle task
  `checkovCheck`, a step of `check`, so of `./gradlew build`. Without Checkov it is skipped with a
  warning; CI installs it and is the hard gate. `.githooks/pre-commit` checks staged workflow files.
  No new required check, no secret.
- No baseline file. The first run is fixed to the end: a finding is either fixed or accepted with
  `skip-check` in `.checkov.yaml` and a comment that gives the reason. The check starts green with
  nothing hidden.
- The review agent's instructions fail a pull request that adds a skip or loosens
  `.checkov.yaml` without a reason, and the coding agent's prompt says to fix the cause, not to
  skip.
- Test: `.github/iac.test.sh` (a step of `build`) builds a fixture with a workflow that has a known
  bad setting and one that is clean. The script must fail on the first with rule id and file, pass
  on the second and honour a skip, so a gate that scans nothing is noticed. No network.

**Process:** built in a local session and committed directly to `main`. [process.md](process.md)
and `CLAUDE.md` (build, hook) are updated.

**Not in this step:** Terraform or OpenTofu, Checkov on the `Dockerfile`, `fly.toml` or the shell
scripts, a baseline file, Checkov's secrets scan, a separate required check, a mechanical guard
for `.checkov.yaml`.

**Risks:** the coding agent has no `workflows` permission, so a finding in a workflow is fixed by a
human in a local session. The only guard against a skip added to silence a finding is the review
agent, and `.checkov.yaml` is a file an agent can edit, so the diff must show it. A new Checkov
release can add rules that fail an unchanged workflow; the pin and hashes make the update a
deliberate one.

**Done when**

- [ ] `./gradlew build` fails on a workflow with an insecure setting and passes without
- [ ] `iac.test.sh` shows that the script reports the rule and file, honours a skip, and passes a
  clean workflow
- [ ] The pre-commit hook refuses a commit with such a workflow
- [ ] CI `build` fails on it in a pull request (throwaway)
- [ ] The existing workflows pass, every skip has a reason
- [ ] `process.md` and `CLAUDE.md` describe where the check runs

## Step 17: an LLM reviews every pull request for security weaknesses

**Result:** a pull request with a weakness that no pattern scanner (Trivy, gitleaks, Checkov,
PMD, ESLint) can see, such as an agent that acts on untrusted text, a workflow that runs code of
the pull request with a secret, or a missing authorization check, fails a check `security`. Each
finding names file and line, the path from the entry point to the effect, and the fix, so that the
coding agent can fix it without asking.

**Scope**

- A job `security` in `review.yml`, next to `smells`, with a read-only token and no secret
  (like `smells`, it reads code of the pull request). It runs the Claude Code action with its own
  prompt and fresh context, before `review` starts, and on an agent branch after phase 2. Dependabot's
  own runs skip it (no secret). It needs the same `CLAUDE_CODE_OAUTH_TOKEN` as `review`, so the
  token goes to a job that reads files of the pull request; the tools of the job are limited to
  `Read`, `Glob`, `Grep`, `Write` and `git`/`gh pr` reads, as in `review`.
- The prompt and its context come from `main`, in `.github/security/`, not from the pull
  request:
  - `threat-model.md`: what this project trusts and what not, taken from the risks of steps 3, 4,
    7, 8, 9 and 10: the preview apps run unreviewed code and hold a token, the idea and the chat
    are untrusted text for an agent that can edit labels, the Fly org token and the IONOS key live
    in `infra.yml`, `agent.yml` and `review.yml` run with secrets over a pull request.
  - `attack-classes.md`: a short list of the classes that apply here, from the
    [security-audit skill of Cloudflare](https://github.com/cloudflare/security-audit-skill)
    (MIT): indirect prompt injection, excessive agency and confused deputy, tool-argument
    injection, insecure output rendering (`AI-AND-LLM.md`); untrusted code in a privileged
    workflow, workflow expression injection, cache and artifact trust mixing, automation identity
    overreach (`SUPPLY-CHAIN-AND-RELEASE.md`); secrets and runtime configuration
    (`CLOUD-AND-DEPLOYMENT.md`); authentication and authorization (`WEB-PROTOCOL-AND-AUTH.md`).
    The text is written for this repository, not copied; the source is named in a comment.
  - `known-controls.md`: what the other checks already enforce, so that the review does not
    report it again.
- The method is the one of the skill, scaled down: one pass over the files of the pull request
  and the code around them; every candidate is traced from a lower-trust entry point to the
  effect; then the job tries to disprove each candidate (a control on the path, no impact, an
  impossible precondition) before it reports it. Three verdicts: `confirmed` (complete trace and
  the effect), `needs_validation` (one exact open fact, no severity) and `rejected`. Only
  `confirmed` fails the check. A missing second layer of defence is a hardening note, not a
  finding. Severity is likelihood times impact.
- The job writes `## Security round <n>` with the confirmed findings (file and line, trace, effect,
  fix) as a comment. On an agent branch it starts the coding agent, at most 3 rounds, then the
  pull request waits for the human, as the smell check does. `needs_validation` and `rejected`
  go into the step summary, not into the comment.
- No sandbox, no coverage ledger, no JSON schema, no sub-agents: the job reads source and runs
  no code of the pull request. Everything it needs from the skill fits in the three files above.
- `.github/security/` and the prompt are files an agent can edit, so the review agent's
  instructions fail a pull request that shortens or loosens them without a reason.
- Test: a fixture pull request with a planted weakness (a workflow that passes an issue title into
  a shell command with a secret in the environment) and a clean one. The expected result is
  checked against the verdict file by a script, `.github/security.test.sh`, in `build`, without
  the model: it tests the parts around it (reading the verdict, the round counter, the skip for
  Dependabot). The model itself is exercised in the throwaway pull request below.

**Process:** built in a local session and committed directly to `main`, including the workflow
change. [process.md](process.md) and `CLAUDE.md` are updated.

**Not in this step:** the full multi-agent audit of the skill (see the candidates), a sandbox for
target code, running the job locally or in `.githooks/pre-commit` (it costs subscription limit and
time on every commit), a required check (the first runs show how many false positives it gives),
findings of old code outside the diff.

**Risks:** an LLM misses things and invents things; a false positive costs a round of the coding
agent, a miss gives false confidence, so the check starts as not required and is made required
only when its results have been read for a while. The job reads untrusted code and text with a
model token, so a prompt injection in the diff can aim at the verdict itself: the job has no
secret but that token, no write permission but the comment, and the verdict is a file the job
writes, so an injected "PASS" is possible. This is why the check is not the only gate: the review
agent and the human stay. The rounds use up subscription limit, hence the limit of 3. The prompt
and the attack classes age; the skill is an external source and is read again when a step touches
security.

**Done when**

- [ ] A workflow of a pull request with a known script injection fails `security` with file, line
  and fix (throwaway)
- [ ] A clean pull request passes, and a hardening note does not fail it
- [ ] On an agent branch the coding agent receives `## Security round <n>`, at most 3 rounds
- [ ] `needs_validation` and `rejected` appear in the summary only
- [ ] Dependabot's own runs skip the job
- [ ] `.github/security.test.sh` passes in `build`
- [ ] `process.md` and `CLAUDE.md` describe where the check runs and that it is not required yet

## Step 18: a vulnerability alert without a Dependabot pull request is fixed by an agent

**Result:** an open Dependabot alert for which Dependabot opens no pull request (the fixed version
is outside the range that the parent package declares, as with `katex` under
`micromark-extension-math`, alert 1) no longer waits for the human. A nightly job finds it and the
coding agent opens a pull request with the smallest fix, or says why there is none.

**Scope**

- A workflow `alert-fixes.yml`, nightly after Dependabot's daily run and on request
  (`workflow_dispatch`). It lists the open alerts of the repository (`gh api
  repos/{repo}/dependabot/alerts?state=open`) and takes the oldest one that is at least a day old
  and has no open pull request on a `dependabot/*` branch that names the package. One alert per
  run, so that a failure does not hide behind a second fix.
- The `GITHUB_TOKEN` cannot read Dependabot alerts. A fine-grained token with only "Dependabot
  alerts: read" (secret `ALERTS_GITHUB_TOKEN`) is used in the listing step and nowhere else; the
  job checks out no code of a pull request.
- The job starts `agent.yml` with a new input `alert=<number>`, next to `dependency`. The agent
  works on the branch `agent/alert-<n>`, without issue, scenarios or phases (a pull request from
  a branch that is not `agent/issue-<n>` has no acceptance criteria). It gets the advisory, the
  vulnerable range, the patched version and `pnpm why` or `./gradlew dependencyInsight` for the
  path. The order of its options: raise the direct dependency that brings the package in; else a
  `pnpm.overrides` entry or a Gradle constraint with a comment that names the alert and the reason;
  else stop. It changes nothing else, and runs `./gradlew build` before it pushes.
- The pull request has no demo tour (nothing to demo) and links the alert. The checks run as for
  any agent pull request: `build`, `secret-scan`, `image-scan`, and the review of the diff.
- A human merges it. An override outside the declared range of a parent is the kind of change the
  human should see once; unlike Dependabot's own pull requests it is not merged by itself.
- The agent never dismisses an alert. When there is no safe fix (no patched version, the override
  breaks `build`), it opens the issue "Alert <n>: <package>" with what it tried and the choice
  (wait, accept the risk and dismiss, replace the package), and the job does not pick that alert
  again while the issue is open. After a pull request is closed without a merge it does the same.
- At most 3 rounds of failed checks on that pull request, then it waits for the human, as in step 7.

**Process:** built in a local session and committed directly to `main`, including the workflow
changes. [process.md](process.md) gets a row for the alert without a pull request.

**Not in this step:** alerts in versions that the Spring Boot BOM manages (they come with the next
Boot update, see step 7), grouping of several alerts in one pull request, auto-merge of the fix,
dismissing alerts, alerts of the container image (step 8 has its own issue).

**Risks:** the agent changes dependency files on its own judgement. An override can break a
parent package at run time in a way the tests do not show; this is why a human merges. The extra
token can read the alerts of the repository, which list vulnerabilities that are not fixed yet;
it has no write permission. An advisory text is untrusted input for the agent (prompt
injection): it works on the diff of dependency files only, and the review of the pull request
reads that diff.

**Done when**

- [ ] The alert of `katex` (alert 1) becomes a pull request with an override or a raised parent,
  linked to the alert (proof with the real alert)
- [ ] An alert with an open Dependabot pull request is skipped
- [ ] An alert without a safe fix produces the issue and is not picked again
- [ ] After 3 failed rounds the pull request waits for the human with a comment
- [ ] `process.md` and `CLAUDE.md` describe the workflow, the token and the human merge

## Candidates for later steps

Not planned, only to keep ideas. The order is decided when a step is done.

- The full audit of the [security-audit skill of Cloudflare](https://github.com/cloudflare/security-audit-skill)
  (MIT) as an occasional manual run on `main`, in a sandbox, outside CI: reconnaissance, coverage
  ledger, hunters, independent verifiers. Worth it before a release or after a big change of the
  trust boundaries; one run finds about half of what repeated runs find.
- Strengthen the harness: what the agents need to work more reliably (feedback such as checks
  and tests, instructions, guardrails, observability), based on what the run with issue #1 shows.
- Edit notes.
- Linting and formatting, once style discussions start to cost time.
- Database migrations (e.g. Flyway), with the first schema change that `create table if not
  exists` cannot express.
- "Als neue Idee" in the preview bar: feedback that does not block the merge (an idea, polish, a
  nice-to-have) becomes a new idea with the label `refine` instead of going to the coding agent,
  so the pull request does not grow. Only blocking feedback stays `## Human feedback`.
- WIP limit 1 for `agent`: "Freigeben" is refused while another idea holds the slot (label
  `agent` or an open pull request `agent/issue-<n>`); the idea that holds it may be released
  again (amended delta). The button says which idea is in the way. Fewer late conflicts and
  previews.
- Assumptions instead of stopping: where an agent stops today and waits for the human (after 3
  rounds of review or `acceptance`, an open question in refinement), it decides by default rules
  instead (follow an existing pattern, the more restrictive variant, the smallest scope) and
  writes the assumption down. Every assumption becomes a step of the demo tour ("Annahme: …"),
  where the human confirms it or answers with "Passt nicht".
- Size limits and vertical slicing: an idea with more than about 12 scenarios is too big for one
  pull request and one demo. The refine agent splits it into several ideas, each a thin slice
  through all layers that can be demoed on its own, never along layers (domain, API, UI).
- German JGiven: the acceptance tests extend the German base classes of JGiven 3.0
  (`com.tngtech.jgiven.junit5.lang.de.SzenarioTest`, stages from `com.tngtech.jgiven.lang.de.Stufe`
  with `gegeben`, `wenn`, `dann`, `und`), so the report has German intro words like the scenarios.
  `report.mjs` then reads `wenn`, `dann` and `und` (the keyword map of `gherkin.mjs` has them
  already). Do it in one commit on `main` before a pull request uses it, because `acceptance`
  compares the report with the one of `main`; every existing test and stage changes. Only after
  step 6.
- A check that comes sooner and judges better in phase 1: today the coding agent learns about a
  finding of `acceptance` only after the push, `build` and the check, about ten minutes a round, and
  it cannot run the check itself (no `node` in its tools, no model token for the judgement of the
  stage methods). Two parts. First, a script for the agent (`.github/acceptance/local.sh` and its
  line in `allowedTools`) that runs the deterministic comparison and the judgement before it pushes,
  like `smells` in step 9. Second, the question to Haiku in `stages.mjs` says that in phase 1 the
  production code is a stub, so missing behaviour behind the stub is no finding, and only what the
  agent can change in phase 1 counts as a round. Seen on PR #46 (issue #45): the judgement asked
  for a length check in `NoteText.of`, which phase 1 must not write, and three rounds went on
  findings of the wording.
- The pushes of a dispatched round of the coding agent (fix, phase 2) run without approval again.
  Today they carry the identity `github-actions[bot]`, which GitHub counts as a first-time
  contributor (the setting is `first_time_contributors`), so `CI`, `Review` and `Acceptance` wait
  for a click on "Approve and run workflows" after every push (seen on PR #46, five times). Two
  ways: find out why the fix step no longer pushes with the token of the Claude app, as the earlier
  pull requests did (`claude[bot]`), or set the approval policy to
  `first_time_contributors_new_to_github`, which also lets forks of older accounts run without
  approval. Not tried; the first costs runs, the second loosens the gate for forks.
