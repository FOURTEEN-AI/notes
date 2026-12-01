package de.fourteen.notes.web;

import de.fourteen.notes.application.NoteService;
import de.fourteen.notes.domain.Note;
import java.time.OffsetDateTime;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notes")
class NoteController {

    record NewNote(@Nullable String text) {}

    /** A note as the frontend reads it. */
    record NoteResponse(long id, String text, OffsetDateTime createdAt) {

        static NoteResponse of(Note note) {
            return new NoteResponse(note.id().value(), note.text().value(), note.createdAt());
        }
    }

    private final NoteService notes;

    NoteController(NoteService notes) {
        this.notes = notes;
    }

    @GetMapping
    List<NoteResponse> list() {
        return notes.list().stream().map(NoteResponse::of).toList();
    }

    // JSON only: a cross-site form cannot send it, which is the CSRF protection (see
    // SecurityConfiguration).
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    NoteResponse create(@RequestBody NewNote note) {
        return NoteResponse.of(notes.create(note.text()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id) {
        notes.delete(id);
    }
}
