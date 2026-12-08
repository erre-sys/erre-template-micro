package ec.com.erre.plantilla.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class NoteTest {

    private static final UUID ID = UUID.fromString("0b7e3c1e-5a0d-4c47-9a39-1f3a3c5d7e21");

    @Test
    void aNoteNeedsAnIdAndATitle() {
        assertThatThrownBy(() -> new Note(null, "Título", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Note(ID, " ", null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Note(ID, null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theTitleAndTheBodyHaveAMaximumLength() {
        var longTitle = "t".repeat(Note.TITLE_MAX + 1);
        var longBody = "b".repeat(Note.BODY_MAX + 1);

        assertThatThrownBy(() -> new Note(ID, longTitle, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Note(ID, "Título", longBody))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theBodyIsOptionalButNeverBlank() {
        assertThat(new Note(ID, "Título", null).body()).isNull();
        assertThatThrownBy(() -> new Note(ID, "Título", "  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aNewNoteHasNoAuditYet() {
        assertThat(new Note(ID, "Título", "Texto").audit()).isNull();
    }
}
