package de.fourteen.notes.domain;

/** The number of a pull request. */
public record PullRequestNumber(int value) {

    public ThreadNumber thread() {
        return new ThreadNumber(value);
    }
}
