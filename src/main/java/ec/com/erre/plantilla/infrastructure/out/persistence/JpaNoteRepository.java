package ec.com.erre.plantilla.infrastructure.out.persistence;

import ec.com.erre.plantilla.domain.Note;
import ec.com.erre.plantilla.domain.port.NoteRepository;
import ec.com.erre.plantilla.domain.port.ResultPage;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

/** Adapter: implements the domain port with JPA. */
@Repository
class JpaNoteRepository implements NoteRepository {

    /** Newest first, then by id, so pages are stable when two notes share the same instant. */
    private static final Sort NEWEST_FIRST =
            Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id"));

    private final NoteJpaRepository jpa;

    JpaNoteRepository(NoteJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public ResultPage<Note> findPage(int page, int size) {
        var result = jpa.findAll(PageRequest.of(page, size, NEWEST_FIRST));
        return new ResultPage<>(
                result.getContent().stream().map(NoteEntity::toDomain).toList(),
                page,
                size,
                result.getTotalElements());
    }

    @Override
    public Optional<Note> findById(UUID id) {
        return jpa.findById(id).map(NoteEntity::toDomain);
    }

    /** Flushes so the audit (filled in when the row reaches the database) is in the result. */
    @Override
    public Note save(Note note) {
        return jpa.saveAndFlush(NoteEntity.from(note)).toDomain();
    }
}
