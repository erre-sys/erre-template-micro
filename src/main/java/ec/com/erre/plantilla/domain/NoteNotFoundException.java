package ec.com.erre.plantilla.domain;

import java.util.UUID;

/** No note has the given id. */
public class NoteNotFoundException extends RuntimeException {

    private final UUID id;

    public NoteNotFoundException(UUID id) {
        super("Note not found: " + id);
        this.id = id;
    }

    public UUID id() {
        return id;
    }
}
