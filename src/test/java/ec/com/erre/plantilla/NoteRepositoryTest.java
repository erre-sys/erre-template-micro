package ec.com.erre.plantilla;

import static org.assertj.core.api.Assertions.assertThat;

import ec.com.erre.plantilla.domain.Note;
import ec.com.erre.plantilla.domain.port.NoteRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

/** The migrations and the JPA adapter, against a real PostgreSQL (Testcontainers). */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class NoteRepositoryTest {

    @Autowired NoteRepository repository;

    private static void signIn(String username) {
        SecurityContextHolder.getContext()
                .setAuthentication(
                        UsernamePasswordAuthenticationToken.authenticated(
                                username, null, List.of()));
    }

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void savesANoteWithWhoCreatedItAndWhen() {
        signIn("eromero");
        var id = UUID.randomUUID();

        var saved = repository.save(new Note(id, "Revisar la cámara", "Marca 6 °C"));

        assertThat(saved.audit().createdBy()).isEqualTo("eromero");
        assertThat(saved.audit().createdAt()).isNotNull();
        assertThat(repository.findById(id)).contains(saved);
    }

    @Test
    void aNoteSavedWithoutAUserIsAttributedToTheSystem() {
        var saved = repository.save(new Note(UUID.randomUUID(), "Del sistema", null));

        assertThat(saved.audit().createdBy()).isEqualTo("system");
        assertThat(saved.body()).isNull();
    }

    @Test
    void listsTheNewestFirstInPages() {
        repository.save(new Note(UUID.randomUUID(), "Primera", null));
        repository.save(new Note(UUID.randomUUID(), "Segunda", null));
        repository.save(new Note(UUID.randomUUID(), "Tercera", null));

        var firstPage = repository.findPage(0, 2);

        assertThat(firstPage.totalElements()).isEqualTo(3);
        assertThat(firstPage.totalPages()).isEqualTo(2);
        assertThat(firstPage.content())
                .extracting(Note::title)
                .containsExactly("Tercera", "Segunda");
    }

    @Test
    void anUnknownIdFindsNothing() {
        assertThat(repository.findById(UUID.randomUUID())).isEmpty();
    }
}
