# erre-template-micro

Plantilla de microservicio de erre: Java 25, Spring Boot 4.2, arquitectura hexagonal, contrato primero (OpenAPI) y CI con 5 checks obligatorios. Es la misma base de `erre-inventario`, sin su negocio, con un ejemplo pequeño (`notes`) que cruza todas las capas.

> No se crean repos a mano desde esta plantilla: los crea OpenTofu desde `erre-infra` (ADR 0033).

## Cómo nace un servicio

1. En `erre-infra/tofu/dev/github.tf` se agrega el módulo del repo, con `plantilla = "erre-template-micro"` y el paquete Java en inglés (`paquete_java = "business"` para `erre-negocio`). `tofu apply` crea el repo, sus reglas de rama y la variable `PAQUETE_JAVA`.
2. Al crearse el repo corre el workflow **`inicializar`**: renombra el paquete, las clases, el contrato y los nombres del servicio, abre el PR *chore: inicializa el servicio …* y lanza el CI sobre esa rama.
3. Se revisa y se mergea ese PR. Desde ahí el servicio es independiente de la plantilla.

Si `inicializar` falla porque falta el paquete, se lanza a mano desde **Actions → inicializar → Run workflow**, escribiendo el paquete.

## Qué se renombra

| En la plantilla | En `erre-negocio` (paquete `business`) |
|---|---|
| Paquete `ec.com.erre.plantilla` | `ec.com.erre.business` |
| `PlantillaApplication` | `BusinessApplication` |
| `openapi/plantilla-api.yaml` | `openapi/business-api.yaml` |
| `template-micro` (nombre del servicio, ruta `/api/v1/template-micro`) | `negocio` |
| `erre-template-micro` (`artifactId`, SonarCloud) | `erre-negocio` |
| Este README | `README.servicio.md`, con los nombres del servicio |

`.github/` no se toca: el CI y `inicializar` sacan lo que necesitan del nombre del repo.

## Qué trae

- **Hexagonal**: `domain` (sin Spring, JPA ni Lombok), `application` (casos de uso) e `infrastructure` (REST, JPA, seguridad, configuración). ArchUnit hace fallar el build si alguien rompe las capas.
- **Contrato primero**: `openapi/plantilla-api.yaml`; las pruebas validan cada respuesta contra el contrato.
- **Errores**: Problem Details (RFC 9457) con `code` estable y mensajes en español (`messages.properties`).
- **Seguridad**: tokens de Keycloak (realm `erre`); los roles se traducen a permisos en `Permissions`.
- **Datos**: PostgreSQL con Flyway; auditoría de quién y cuándo (UTC); Testcontainers en las pruebas.
- **CI** (`.github/workflows/ci.yml`): `compilar-y-probar` (pruebas, ArchUnit, Spotless, JaCoCo, SonarCloud), `secretos` (gitleaks), `dependencias` (Trivy), `titulo-pr` y `ramas` (Gitflow).
  - SonarCloud se omite, con un aviso, mientras el repo no tenga el secreto `SONAR_TOKEN`.
  - `publicar-imagen` y `proponer-despliegue` solo corren cuando el repo tiene la variable `DESPLIEGUE_APP_CLIENT_ID`, es decir, cuando el servicio ya se despliega.

## El ejemplo `notes`

Crear, ver y listar notas: contrato, dominio (`Note`), caso de uso (`NoteService`), puerto (`NoteRepository`), REST (`NoteController`), JPA (`NoteEntity`), Flyway (`V1__notes.sql`) y pruebas de cada capa. Sirve de referencia para el primer recurso del servicio, y se borra cuando ese recurso existe.

## Cambiar la plantilla

Igual que cualquier repo de erre: rama `feature/*`, PR con squash a `develop`, los 5 checks en verde. Los servicios ya creados **no** reciben los cambios de la plantilla: si un cambio les sirve, se lleva a cada uno con su propio PR.

## Licencia
[AGPL-3.0](LICENSE).
