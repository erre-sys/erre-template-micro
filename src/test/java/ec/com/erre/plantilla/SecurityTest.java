package ec.com.erre.plantilla;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;

/**
 * Checks which paths are public and which require a token, and that Actuator only answers on the
 * management port, with the service really running.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class SecurityTest {

    @Value("${local.server.port}")
    int port;

    @Value("${local.management.port}")
    int managementPort;

    private final HttpClient client = HttpClient.newHttpClient();

    private int status(int targetPort, String path) throws Exception {
        var request =
                HttpRequest.newBuilder(URI.create("http://localhost:" + targetPort + path)).build();
        return client.send(request, BodyHandlers.discarding()).statusCode();
    }

    @Test
    void healthIsPublicForKubernetesOnTheManagementPort() throws Exception {
        assertThat(status(managementPort, "/actuator/health/liveness")).isEqualTo(200);
        assertThat(status(managementPort, "/actuator/health/readiness")).isEqualTo(200);
    }

    @Test
    void actuatorIsNotServedOnTheApplicationPort() throws Exception {
        assertThat(managementPort).isNotEqualTo(port);
        assertThat(status(port, "/actuator/health")).isNotEqualTo(200);
    }

    @Test
    void everyOtherPathRequiresAToken() throws Exception {
        assertThat(status(port, "/notes")).isEqualTo(401);
    }

    @Test
    void aWriteWithoutAnyTokenIsRejectedByCsrfWith403() throws Exception {
        var request =
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/notes"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString("{}"))
                        .build();

        assertThat(client.send(request, BodyHandlers.discarding()).statusCode()).isEqualTo(403);
    }
}
