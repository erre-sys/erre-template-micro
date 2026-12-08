# erre-template-micro

Microservicio **template-micro** de erre. Contrato: [`openapi/plantilla-api.yaml`](src/main/resources/openapi/plantilla-api.yaml). Ruta pública: `/api/v1/template-micro`.

## Requisitos
- **Java 25**: el archivo `.java-version` lo fija con jenv.
- **Docker** (Colima): las pruebas y el desarrollo local levantan PostgreSQL con Testcontainers. `colima start --cpu 2 --memory 3 --vm-type vz`.

## Comandos
| Para qué | Comando |
|---|---|
| Compilar, probar y verificar todo | `./mvnw verify` |
| Formatear el código | `./mvnw spotless:apply` |
| Correr el servicio en local (con PostgreSQL en un contenedor) | `./mvnw spring-boot:test-run` |

Nunca se guardan bases de datos, volcados ni archivos `.env` en el repo.

## Arquitectura
Hexagonal, en un solo módulo. `ArchitectureTest` (ArchUnit) hace fallar el build si se rompe:
- `domain`: modelo y reglas. Sin Spring, sin JPA, sin Lombok.
- `application`: casos de uso.
- `infrastructure`: REST, persistencia JPA (único lugar con Lombok), seguridad y configuración.

Contrato primero: el archivo OpenAPI manda, y las pruebas validan cada respuesta contra él. Errores con Problem Details y mensajes en español (`messages.properties`).

## Flujo de trabajo
Gitflow: ramas `feature/*` → PR con **squash** a `develop`; `release/*` y `hotfix/*` → PR con **merge commit** a `main`. Commits con *Conventional Commits* (`feat:`, `fix:`, `docs:`…). El CI tiene 5 checks obligatorios: `compilar-y-probar`, `secretos`, `dependencias`, `titulo-pr` y `ramas`.

## Licencia
[AGPL-3.0](LICENSE).
