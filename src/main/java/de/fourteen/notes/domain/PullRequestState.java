package de.fourteen.notes.domain;

/** Where a pull request stands on GitHub; a closed pull request that was merged is MERGED. */
public enum PullRequestState {
    OPEN,
    CLOSED,
    MERGED
}
