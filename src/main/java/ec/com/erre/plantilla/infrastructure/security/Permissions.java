package ec.com.erre.plantilla.infrastructure.security;

import java.util.Map;
import java.util.Set;

/**
 * Permissions checked by the API, and the realm roles (Keycloak, realm erre) that grant them. The
 * mapping lives in the service, so changing what a role can do is a reviewed code change.
 */
public final class Permissions {

    public static final String NOTES_READ = "notes:read";
    public static final String NOTES_CREATE = "notes:create";

    private static final Map<String, Set<String>> BY_ROLE =
            Map.of(
                    "ADMIN", Set.of(NOTES_READ, NOTES_CREATE),
                    "CAJERO", Set.of(NOTES_READ),
                    "VENDEDOR", Set.of(NOTES_READ));

    private Permissions() {}

    /** Permissions granted by a realm role; none for an unknown role. Role names are exact. */
    public static Set<String> grantedBy(String role) {
        return BY_ROLE.getOrDefault(role, Set.of());
    }
}
