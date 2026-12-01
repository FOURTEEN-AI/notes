package de.fourteen.notes.domain;

import org.jspecify.annotations.Nullable;

/** What a note says. It is never blank; the text is kept as it was written. */
public record NoteText(String value) {

    public NoteText {
        if (value.isBlank()) {
            throw new DomainException(DomainException.Kind.INVALID, "text must not be blank");
        }
        if (value.length() > 280) {
            throw new DomainException(
                    DomainException.Kind.INVALID, "text too long (at most 280 characters)");
        }
    }

    /** For input that may be missing: a missing text is as invalid as a blank one. */
    public static NoteText of(@Nullable String text) {
        if (text == null) {
            throw new DomainException(DomainException.Kind.INVALID, "text must not be blank");
        }
        return new NoteText(text);
    }
}
