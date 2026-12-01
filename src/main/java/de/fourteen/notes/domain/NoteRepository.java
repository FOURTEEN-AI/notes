package de.fourteen.notes.domain;

import java.util.List;

/** Where the notes are kept. */
public interface NoteRepository {

    /** All notes, newest first. */
    List<Note> newestFirst();

    Note add(NoteText text);

    /** False if there is no note with this id. */
    boolean remove(NoteId id);
}
