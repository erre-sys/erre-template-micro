package ec.com.erre.plantilla.infrastructure.in.rest;

import ec.com.erre.plantilla.application.NoteService;
import ec.com.erre.plantilla.infrastructure.security.Permissions;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Notes, the example of the template: {@code /notes}, public as {@code
 * /api/v1/template-micro/notes} (the Ingress strips the prefix). Each operation checks its
 * permission.
 */
@RestController
@RequestMapping("/notes")
public class NoteController {

    private static final String CAN_READ = "hasAuthority('" + Permissions.NOTES_READ + "')";
    private static final String CAN_CREATE = "hasAuthority('" + Permissions.NOTES_CREATE + "')";

    private final NoteService notes;

    public NoteController(NoteService notes) {
        this.notes = notes;
    }

    @GetMapping
    @PreAuthorize(CAN_READ)
    public PageResponse<NoteResponse> list(
            @RequestParam(name = "page", defaultValue = "0")
                    @Min(value = 0, message = "{page.invalid}")
                    int page,
            @RequestParam(name = "size", defaultValue = "" + ApiPatterns.PAGE_SIZE_DEFAULT)
                    @Min(value = 1, message = "{size.invalid}")
                    @Max(value = ApiPatterns.PAGE_SIZE_MAX, message = "{size.invalid}")
                    int size) {
        return PageResponse.of(notes.list(page, size), NoteResponse::from);
    }

    @GetMapping("/{id}")
    @PreAuthorize(CAN_READ)
    public NoteResponse get(@PathVariable("id") UUID id) {
        return NoteResponse.from(notes.get(id));
    }

    @PostMapping
    @PreAuthorize(CAN_CREATE)
    public ResponseEntity<NoteResponse> create(@Valid @RequestBody NoteCreateRequest request) {
        var created = notes.create(request.toNewNote());
        var location =
                ServletUriComponentsBuilder.fromCurrentRequest()
                        .path("/{id}")
                        .buildAndExpand(created.id())
                        .toUri();
        return ResponseEntity.created(location).body(NoteResponse.from(created));
    }
}
