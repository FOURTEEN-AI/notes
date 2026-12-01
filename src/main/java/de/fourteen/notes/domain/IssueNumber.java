package de.fourteen.notes.domain;

/** The number of an issue, which is the number of an idea. */
public record IssueNumber(int value) {

    public ThreadNumber thread() {
        return new ThreadNumber(value);
    }
}
