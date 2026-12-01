package de.fourteen.notes.domain;

/**
 * An idea on GitHub. refining: the label `refine` is still set, so the refine agent has not
 * released the idea.
 */
public record Issue(IssueNumber number, IdeaTitle title, IdeaDescription body, boolean refining) {

    /** The coding agent works on this branch. */
    public Branch branch() {
        return Branch.ofAgent(number);
    }

    /** The preview app of a pull request, as ci.yml names it. */
    public Url previewUrl() {
        return new Url("https://notes-fourteen-it-issue-%d.fly.dev".formatted(number.value()));
    }
}
