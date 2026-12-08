package ec.com.erre.plantilla.infrastructure.in.rest;

import ec.com.erre.plantilla.domain.Note;
import java.time.Instant;
import java.util.UUID;

/** A note as the API returns it (contract: {@code Note}). */
record NoteResponse(UUID id, String title, String body, String createdBy, Instant createdAt) {

    static NoteResponse from(Note note) {
        var audit = note.audit();
        return new NoteResponse(
                note.id(),
                note.title(),
                note.body(),
                audit == null ? null : audit.createdBy(),
                audit == null ? null : audit.createdAt());
    }
}
