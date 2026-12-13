package ec.com.erre.plantilla.application;

import ec.com.erre.plantilla.domain.Note;
import ec.com.erre.plantilla.domain.NoteNotFoundException;
import ec.com.erre.plantilla.domain.port.EventPublisher;
import ec.com.erre.plantilla.domain.port.NoteRepository;
import ec.com.erre.plantilla.domain.port.ResultPage;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of notes. Permissions are checked by the REST adapter. Creating a note tells the other
 * services ({@value #NOTE_CREATED}), as an example of publishing an event.
 */
@Service
@Transactional(readOnly = true)
public class NoteService {

    public static final String NOTE_CREATED = "template.note.created";

    private final NoteRepository notes;
    private final EventPublisher events;
    private final Supplier<UUID> ids;

    @Autowired
    public NoteService(NoteRepository notes, EventPublisher events) {
        this(notes, events, UUID::randomUUID);
    }

    /** With fixed ids, for the tests. */
    NoteService(NoteRepository notes, EventPublisher events, Supplier<UUID> ids) {
        this.notes = notes;
        this.events = events;
        this.ids = ids;
    }

    public ResultPage<Note> list(int page, int size) {
        return notes.findPage(page, size);
    }

    public Note get(UUID id) {
        return notes.findById(id).orElseThrow(() -> new NoteNotFoundException(id));
    }

    /** The note and its event are saved together: both or neither. */
    @Transactional
    public Note create(NewNote newNote) {
        var note = notes.save(newNote.toNote(ids.get()));
        events.publish(NOTE_CREATED, 1, new NoteCreated(note.id(), note.title()));
        return note;
    }
}
