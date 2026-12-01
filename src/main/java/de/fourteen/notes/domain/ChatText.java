package de.fourteen.notes.domain;

import org.jspecify.annotations.Nullable;

/** What a message in the chat of an idea says. It is never blank and has no outer whitespace. */
public record ChatText(String value) {

    public ChatText {
        if (value.isBlank() || !value.equals(value.strip())) {
            throw new DomainException(DomainException.Kind.INVALID, "text must not be blank");
        }
    }

    /** For input that may be missing: a missing text is as invalid as a blank one. */
    public static ChatText of(@Nullable String text) {
        if (text == null) {
            throw new DomainException(DomainException.Kind.INVALID, "text must not be blank");
        }
        return new ChatText(text.strip());
    }
}
