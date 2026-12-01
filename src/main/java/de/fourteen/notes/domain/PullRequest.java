package de.fourteen.notes.domain;

import java.util.Optional;

public record PullRequest(
        PullRequestNumber number,
        PullRequestTitle title,
        PullRequestBody body,
        Url url,
        Branch branch,
        CommitSha sha,
        PullRequestState state) {

    /** The idea this pull request implements, if it is the coding agent's branch. */
    public Optional<IssueNumber> issue() {
        return branch.agentIssue();
    }

    public boolean open() {
        return state == PullRequestState.OPEN;
    }
}
