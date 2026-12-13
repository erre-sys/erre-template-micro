package ec.com.erre.plantilla.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ec.com.erre.plantilla.domain.Note;
import ec.com.erre.plantilla.domain.NoteNotFoundException;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NoteServiceTest {

    private static final UUID FIRST = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SECOND = UUID.fromString("00000000-0000-0000-0000-000000000002");

    private final Iterator<UUID> ids = List.of(FIRST, SECOND).iterator();
    private final InMemoryNoteRepository repository = new InMemoryNoteRepository();
    private final RecordingEventPublisher events = new RecordingEventPublisher();
    private final NoteService service = new NoteService(repository, events, ids::next);

    @Test
    void createsANoteWithANewId() {
        var created = service.create(new NewNote("Revisar la cámara", "Marca 6 °C"));

        assertThat(created.id()).isEqualTo(FIRST);
        assertThat(created.title()).isEqualTo("Revisar la cámara");
        assertThat(created.body()).isEqualTo("Marca 6 °C");
    }

    @Test
    void tellsTheOtherServicesThatTheNoteWasCreated() {
        service.create(new NewNote("Revisar la cámara", null));

        assertThat(events.published())
                .containsExactly(
                        new RecordingEventPublisher.Published(
                                NoteService.NOTE_CREATED,
                                1,
                                new NoteCreated(FIRST, "Revisar la cámara")));
    }

    @Test
    void getsANoteByItsId() {
        service.create(new NewNote("Revisar la cámara", null));

        assertThat(service.get(FIRST).title()).isEqualTo("Revisar la cámara");
    }

    @Test
    void anUnknownIdIsNotFound() {
        assertThatThrownBy(() -> service.get(SECOND))
                .isInstanceOf(NoteNotFoundException.class)
                .extracting(error -> ((NoteNotFoundException) error).id())
                .isEqualTo(SECOND);
    }

    @Test
    void listsTheNewestFirstInPages() {
        service.create(new NewNote("Primera", null));
        service.create(new NewNote("Segunda", null));

        var page = service.list(0, 1);

        assertThat(page.content()).extracting(Note::title).containsExactly("Segunda");
        assertThat(page.totalElements()).isEqualTo(2);
        assertThat(page.totalPages()).isEqualTo(2);
    }

    @Test
    void theDefaultConstructorGeneratesRandomIds() {
        var withRandomIds = new NoteService(new InMemoryNoteRepository(), events);

        var one = withRandomIds.create(new NewNote("Una", null));
        var other = withRandomIds.create(new NewNote("Otra", null));

        assertThat(one.id()).isNotEqualTo(other.id());
    }
}
