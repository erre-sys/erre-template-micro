package ec.com.erre.plantilla.infrastructure.out.persistence;

import ec.com.erre.plantilla.domain.Audit;
import ec.com.erre.plantilla.domain.Note;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * Row of the note table. Lives only in the infrastructure; the domain uses Note. The id comes from
 * the use case, so {@link #isNew()} tells Spring Data to insert instead of looking the row up.
 */
@Entity
@Table(name = "note")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
class NoteEntity implements Persistable<UUID> {

    @Id private UUID id;

    @Column(nullable = false, length = Note.TITLE_MAX)
    private String title;

    @Column(length = Note.BODY_MAX)
    private String body;

    // Who and when, filled in by Spring Data auditing from the user in the token (ADR 0029: UTC).
    @CreatedBy
    @Column(name = "created_by", nullable = false, length = 100, updatable = false)
    private String createdBy;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    static NoteEntity from(Note note) {
        var entity = new NoteEntity();
        entity.setId(note.id());
        entity.setTitle(note.title());
        entity.setBody(note.body());
        return entity;
    }

    /** Not stored yet: the audit is filled in on the first insert. */
    @Override
    public boolean isNew() {
        return createdAt == null;
    }

    Note toDomain() {
        return new Note(id, title, body, new Audit(createdBy, createdAt, null, null));
    }
}
