package de.fourteen.notes.domain;

import org.jspecify.annotations.Nullable;

/** The description of an idea. It may be empty. */
public record IdeaDescription(String value) {

    /** For input that may be missing: no description is an empty one. */
    public static IdeaDescription of(@Nullable String description) {
        return new IdeaDescription(description == null ? "" : description);
    }
}
