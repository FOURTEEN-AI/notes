package de.fourteen.notes.application;

import de.fourteen.notes.domain.DomainException;
import de.fourteen.notes.domain.Note;
import de.fourteen.notes.domain.NoteId;
import de.fourteen.notes.domain.NoteRepository;
import de.fourteen.notes.domain.NoteText;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

@Service
public class NoteService {

    private final NoteRepository notes;

    public NoteService(NoteRepository notes) {
        this.notes = notes;
    }

    public List<Note> list() {
        return notes.newestFirst();
    }

    public Note create(@Nullable String text) {
        return notes.add(NoteText.of(text));
    }

    public void delete(long id) {
        if (!notes.remove(new NoteId(id))) {
            throw new DomainException(DomainException.Kind.NOT_FOUND, "note not found");
        }
    }
}
