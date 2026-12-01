package de.fourteen.notes.domain;

import java.util.List;

/**
 * The few things the app needs from GitHub. GitHub stays the source of truth: the app stores
 * nothing about issues or pull requests itself. Every call fails with a {@link DomainException} of
 * kind UNAVAILABLE without a token, CONFLICT if GitHub refuses, and UPSTREAM_FAILED otherwise.
 */
public interface GitHub {

    /** Creates an issue with the label `refine`, which starts the refine agent. */
    Issue createIssue(IdeaTitle title, IdeaDescription body);

    /** Open issues with the label `refine` or `agent`, newest first. */
    List<Issue> openIdeaIssues();

    List<PullRequest> openPullRequests();

    PullRequest pullRequest(PullRequestNumber number);

    /** The runs of the coding agent, named by the issue or pull request they work on. */
    ActiveRuns activeAgentRuns();

    /** The runs of the refine agent, named by the issue they work on. */
    ActiveRuns activeRefineRuns();

    /** The comments of an issue or pull request, oldest first. */
    List<Comment> comments(ThreadNumber number);

    /** The latest runs of the checks `build`, `review`, `acceptance` and `preview` on a commit. */
    Checks checks(CommitSha sha);

    void comment(ThreadNumber number, CommentBody body);

    /** Swaps the label `refine` of an idea for `agent`, which starts the coding agent. */
    void release(IssueNumber number);

    /** Squash-merges, but only if the head is still the given commit. */
    void merge(PullRequestNumber number, CommitSha sha);
}
