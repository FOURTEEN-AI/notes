package de.fourteen.notes.infrastructure;

import de.fourteen.notes.domain.Branch;
import de.fourteen.notes.domain.CheckState;
import de.fourteen.notes.domain.Checks;
import de.fourteen.notes.domain.CommitSha;
import de.fourteen.notes.domain.IdeaDescription;
import de.fourteen.notes.domain.IdeaTitle;
import de.fourteen.notes.domain.Issue;
import de.fourteen.notes.domain.IssueNumber;
import de.fourteen.notes.domain.PullRequest;
import de.fourteen.notes.domain.PullRequestBody;
import de.fourteen.notes.domain.PullRequestNumber;
import de.fourteen.notes.domain.PullRequestState;
import de.fourteen.notes.domain.PullRequestTitle;
import de.fourteen.notes.domain.Url;
import tools.jackson.databind.JsonNode;

/** What GitHub's JSON says, as the types of the domain. */
final class GitHubJson {

    private GitHubJson() {}

    static Issue toIssue(JsonNode issue) {
        return new Issue(
                new IssueNumber(issue.get("number").asInt()),
                new IdeaTitle(issue.get("title").asString()),
                // An empty description is null.
                new IdeaDescription(
                        issue.path("body").isString() ? issue.get("body").asString() : ""),
                hasLabel(issue, "refine"));
    }

    static PullRequest toPullRequest(JsonNode pr) {
        return new PullRequest(
                new PullRequestNumber(pr.get("number").asInt()),
                new PullRequestTitle(pr.get("title").asString()),
                // An empty description is null.
                new PullRequestBody(pr.path("body").isString() ? pr.get("body").asString() : ""),
                new Url(pr.get("html_url").asString()),
                new Branch(pr.get("head").get("ref").asString()),
                new CommitSha(pr.get("head").get("sha").asString()),
                state(pr));
    }

    static boolean hasLabel(JsonNode issue, String name) {
        return issue.path("labels").values().stream()
                .anyMatch(label -> name.equals(label.path("name").asString()));
    }

    /** The check runs of a commit: the latest run of each check that the app looks at. */
    static Checks toChecks(JsonNode runs) {
        return new Checks(
                checkState(runs, "build"),
                checkState(runs, "review"),
                checkState(runs, "acceptance"),
                checkState(runs, "preview"));
    }

    private static CheckState checkState(JsonNode runs, String name) {
        // A check can run more than once on a commit (re-runs); the highest id is the latest.
        return runs.get("check_runs").values().stream()
                .filter(run -> name.equals(run.path("name").asString()))
                .max((a, b) -> Long.compare(a.get("id").asLong(), b.get("id").asLong()))
                .map(GitHubJson::stateOf)
                .orElse(CheckState.PENDING);
    }

    private static CheckState stateOf(JsonNode run) {
        if (!"completed".equals(run.path("status").asString())) {
            return CheckState.PENDING;
        }
        return "success".equals(run.path("conclusion").asString())
                ? CheckState.SUCCESS
                : CheckState.FAILURE;
    }

    private static PullRequestState state(JsonNode pr) {
        if (pr.path("merged").asBoolean(false)) {
            return PullRequestState.MERGED;
        }
        String state = pr.get("state").asString();
        return switch (state) {
            case "open" -> PullRequestState.OPEN;
            case "closed" -> PullRequestState.CLOSED;
            default -> throw new IllegalStateException("unknown pull request state: " + state);
        };
    }
}
