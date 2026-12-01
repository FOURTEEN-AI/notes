package de.fourteen.notes.domain;

import java.time.OffsetDateTime;

public record Note(NoteId id, NoteText text, OffsetDateTime createdAt) {}
