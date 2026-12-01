package de.fourteen.notes.domain;

import org.jspecify.annotations.Nullable;

/** The title of an idea. It is never blank. */
public record IdeaTitle(String value) {

    public IdeaTitle {
        if (value.isBlank()) {
            throw new DomainException(DomainException.Kind.INVALID, "title must not be blank");
        }
    }

    /** For input that may be missing: a missing title is as invalid as a blank one. */
    public static IdeaTitle of(@Nullable String title) {
        if (title == null) {
            throw new DomainException(DomainException.Kind.INVALID, "title must not be blank");
        }
        return new IdeaTitle(title.strip());
    }
}
