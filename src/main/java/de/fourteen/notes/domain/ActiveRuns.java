package de.fourteen.notes.domain;

import java.util.Set;

/** The workflow runs of one kind that are running or queued, by the number they name. */
public record ActiveRuns(Set<ThreadNumber> numbers) {

    public ActiveRuns {
        numbers = Set.copyOf(numbers);
    }

    public boolean includes(IssueNumber issue) {
        return numbers.contains(issue.thread());
    }

    public boolean includes(PullRequestNumber pullRequest) {
        return numbers.contains(pullRequest.thread());
    }
}
