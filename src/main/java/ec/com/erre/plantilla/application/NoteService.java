package ec.com.erre.plantilla.application;

import ec.com.erre.plantilla.domain.Note;
import ec.com.erre.plantilla.domain.NoteNotFoundException;
import ec.com.erre.plantilla.domain.port.NoteRepository;
import ec.com.erre.plantilla.domain.port.ResultPage;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Use cases of notes. Permissions are checked by the REST adapter. */
@Service
@Transactional(readOnly = true)
public class NoteService {

    private final NoteRepository notes;
    private final Supplier<UUID> ids;

    @Autowired
    public NoteService(NoteRepository notes) {
        this(notes, UUID::randomUUID);
    }

    /** With fixed ids, for the tests. */
    NoteService(NoteRepository notes, Supplier<UUID> ids) {
        this.notes = notes;
        this.ids = ids;
    }

    public ResultPage<Note> list(int page, int size) {
        return notes.findPage(page, size);
    }

    public Note get(UUID id) {
        return notes.findById(id).orElseThrow(() -> new NoteNotFoundException(id));
    }

    @Transactional
    public Note create(NewNote newNote) {
        return notes.save(newNote.toNote(ids.get()));
    }
}
