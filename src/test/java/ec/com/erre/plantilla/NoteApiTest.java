package ec.com.erre.plantilla;

import static ec.com.erre.plantilla.ApiTokens.admin;
import static ec.com.erre.plantilla.ApiTokens.cashier;
import static ec.com.erre.plantilla.ApiTokens.seller;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.filter.ForwardedHeaderFilter;

/**
 * The notes API end to end (security, validation, use cases, PostgreSQL), each response checked
 * against the contract. Every test rolls back.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@Transactional
class NoteApiTest {

    private static final String NOTE =
            """
            {"title": "  Revisar la cámara de frío ", "body": "El termómetro marca 6 °C."}
            """;

    @Autowired WebApplicationContext context;

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc =
                MockMvcBuilders.webAppContextSetup(context)
                        .addFilters(new ForwardedHeaderFilter())
                        .apply(SecurityMockMvcConfigurers.springSecurity())
                        .build();
    }

    private static MockHttpServletRequestBuilder create(String body) {
        return post("/notes").contentType(MediaType.APPLICATION_JSON).content(body).with(csrf());
    }

    // --- Create -----------------------------------------------------------------------------

    @Test
    void theAdminCreatesANote() throws Exception {
        mvc.perform(create(NOTE).with(admin()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", startsWith("http://localhost/notes/")))
                .andExpect(jsonPath("$.title").value("Revisar la cámara de frío"))
                .andExpect(jsonPath("$.body").value("El termómetro marca 6 °C."))
                .andExpect(jsonPath("$.createdBy").value("eromero"))
                .andExpect(ApiContract.matches("Note"));
    }

    @Test
    void theLocationKeepsThePublicPrefixBehindTheIngress() throws Exception {
        mvc.perform(
                        create(NOTE)
                                .with(admin())
                                .header("X-Forwarded-Prefix", "/api/v1/template-micro")
                                .header("X-Forwarded-Host", "app-erre.dev.erre.cloud")
                                .header("X-Forwarded-Proto", "https"))
                .andExpect(status().isCreated())
                .andExpect(
                        header().string(
                                        "Location",
                                        startsWith(
                                                "https://app-erre.dev.erre.cloud/api/v1/template-micro/notes/")));
    }

    @Test
    void aNoteWithoutTitleIsRejectedFieldByField() throws Exception {
        mvc.perform(create("{\"body\": \"Sin título\"}").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.title").value("Datos no válidos"))
                .andExpect(jsonPath("$.errors[0].field").value("title"))
                .andExpect(jsonPath("$.errors[0].message").value("Es obligatorio."))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void aBlankBodyIsRejected() throws Exception {
        mvc.perform(create("{\"title\": \"Título\", \"body\": \"   \"}").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("body"))
                .andExpect(
                        jsonPath("$.errors[0].message")
                                .value("Debe tener entre 1 y 500 caracteres."));
    }

    @Test
    void anUnknownFieldIsRejected() throws Exception {
        mvc.perform(create("{\"title\": \"Título\", \"color\": \"rojo\"}").with(admin()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("color"))
                .andExpect(
                        jsonPath("$.errors[0].message")
                                .value("Este campo no existe o no se puede cambiar."));
    }

    @Test
    void aBodyThatIsNotJsonIsRejected() throws Exception {
        mvc.perform(
                        post("/notes")
                                .contentType(MediaType.TEXT_PLAIN)
                                .content("hola")
                                .with(csrf())
                                .with(admin()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void onlyTheAdminCreatesNotes() throws Exception {
        mvc.perform(create(NOTE).with(cashier()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.detail", containsString("permiso")))
                .andExpect(ApiContract.matches("Problem"));
    }

    // --- Read -------------------------------------------------------------------------------

    @Test
    void anyRoleReadsANoteAndTheNewestComeFirst() throws Exception {
        mvc.perform(create("{\"title\": \"Primera\"}").with(admin()));
        var location =
                mvc.perform(create("{\"title\": \"Segunda\"}").with(admin()))
                        .andReturn()
                        .getResponse()
                        .getHeader("Location");

        mvc.perform(get(location).with(seller()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Segunda"))
                .andExpect(jsonPath("$.body").doesNotExist())
                .andExpect(ApiContract.matches("Note"));
        mvc.perform(get("/notes").param("size", "1").with(cashier()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("Segunda"))
                .andExpect(jsonPath("$.page.size").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(2))
                .andExpect(jsonPath("$.page.totalPages").value(2))
                .andExpect(ApiContract.matches("NotePage"));
    }

    @Test
    void anUnknownNoteIsNotFound() throws Exception {
        mvc.perform(get("/notes/" + UUID.randomUUID()).with(cashier()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOTE_NOT_FOUND"))
                .andExpect(jsonPath("$.title").value("Nota no encontrada"))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void anIdThatIsNotAUuidIsRejected() throws Exception {
        mvc.perform(get("/notes/abc").with(cashier()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("id"))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void rejectsAPageLargerThanTheMaximum() throws Exception {
        mvc.perform(get("/notes").param("size", "101").with(cashier()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("size"))
                .andExpect(jsonPath("$.errors[0].message").value("Debe estar entre 1 y 100."))
                .andExpect(ApiContract.matches("Problem"));
    }

    @Test
    void aRoleWithoutPermissionsCannotRead() throws Exception {
        mvc.perform(get("/notes").with(ApiTokens.as("invitado", "default-roles-erre")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }
}
