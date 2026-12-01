#!/usr/bin/env bash
# PreToolUse hook for Bash (see .claude/settings.json): before `git commit`, asks the Claude session
# whether everything that goes into the commit is its own work (parallel sessions share a checkout
# or leave files behind). A git hook cannot ask the session, so this one denies the first attempt
# with the file list; the session checks, unstages foreign files and retries with OWN_WORK_CHECKED=1.
# Only for local sessions: the agents of GitHub Actions load this file too and have no one to ask.
[ -n "${CI:-}" ] && exit 0
command=$(jq -r '.tool_input.command // ""')
if ! grep -Eq '(^|[;&|(]|&&)[[:space:]]*(GIT_[A-Z_]+=[^[:space:]]+[[:space:]]+)*git([[:space:]]+-[^[:space:]]+)*[[:space:]]+commit' <<< "$command" \
  || grep -q 'OWN_WORK_CHECKED=1' <<< "$command"; then
  exit 0
fi
files=$(git diff --cached --name-status)
if grep -Eq 'git.*commit.*([[:space:]]-[a-zA-Z]*a|--all)' <<< "$command"; then
  files+=$'\n'"$(git diff --name-status | sed 's/^/(-a, not staged yet) /')"
fi
reason="Before committing: is everything below really the work of THIS session? Another session or a leftover may have changed or staged files. Check each file against what you did in this conversation (git diff --cached for the content). Unstage foreign files with 'git restore --staged <path>' and never commit them. If all of it is yours, run the same command again with OWN_WORK_CHECKED=1 in front (OWN_WORK_CHECKED=1 git commit ...).

$files"
jq -n --arg reason "$reason" '{hookSpecificOutput: {hookEventName: "PreToolUse", permissionDecision: "deny", permissionDecisionReason: $reason}}'
