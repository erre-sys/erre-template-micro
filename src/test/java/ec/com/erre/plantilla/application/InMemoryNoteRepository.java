package ec.com.erre.plantilla.application;

import ec.com.erre.plantilla.domain.Note;
import ec.com.erre.plantilla.domain.port.NoteRepository;
import ec.com.erre.plantilla.domain.port.ResultPage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** A fake repository for the use case tests: no Spring, no database. Same rules as the adapter. */
class InMemoryNoteRepository implements NoteRepository {

    private final Map<UUID, Note> notes = new LinkedHashMap<>();

    /** The newest first: the last one saved goes first. */
    @Override
    public ResultPage<Note> findPage(int page, int size) {
        var newestFirst = new ArrayList<>(notes.values());
        Collections.reverse(newestFirst);
        var from = Math.min(page * size, newestFirst.size());
        var to = Math.min(from + size, newestFirst.size());
        return new ResultPage<>(newestFirst.subList(from, to), page, size, newestFirst.size());
    }

    @Override
    public Optional<Note> findById(UUID id) {
        return Optional.ofNullable(notes.get(id));
    }

    @Override
    public Note save(Note note) {
        notes.put(note.id(), note);
        return note;
    }
}
