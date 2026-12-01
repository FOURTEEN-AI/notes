package de.fourteen.notes.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class NoteTextTest {

    @Test
    void a_blank_text_cannot_be_built() {
        assertThatThrownBy(() -> new NoteText("")).isInstanceOf(DomainException.class);
        assertThatThrownBy(() -> new NoteText("  \n\t")).isInstanceOf(DomainException.class);
    }

    @Test
    void a_missing_text_is_as_invalid_as_a_blank_one() {
        assertThatThrownBy(() -> NoteText.of(null))
                .isInstanceOfSatisfying(
                        DomainException.class,
                        e -> assertThat(e.kind()).isEqualTo(DomainException.Kind.INVALID));
    }

    @Test
    void the_text_is_kept_as_it_was_written() {
        assertThat(NoteText.of("  Milch kaufen \n").value()).isEqualTo("  Milch kaufen \n");
    }
}
