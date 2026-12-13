package ec.com.erre.plantilla.application;

import java.util.UUID;

/** Data of the event {@value NoteService#NOTE_CREATED}, version 1. */
public record NoteCreated(UUID noteId, String title) {}
