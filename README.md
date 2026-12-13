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
- **Eventos**: outbox, aplicación única y DLQ con RabbitMQ (ver abajo).
- **CI** (`.github/workflows/ci.yml`): `compilar-y-probar` (pruebas, ArchUnit, Spotless, JaCoCo, SonarCloud), `secretos` (gitleaks), `dependencias` (Trivy), `titulo-pr` y `ramas` (Gitflow).
  - SonarCloud se omite, con un aviso, mientras el repo no tenga el secreto `SONAR_TOKEN`.
  - `publicar-imagen` y `proponer-despliegue` solo corren cuando el repo tiene la variable `DESPLIEGUE_APP_CLIENT_ID`, es decir, cuando el servicio ya se despliega.

## Eventos entre servicios (ADR 0031)

Cada servicio nace con lo necesario para publicar y escuchar eventos en el RabbitMQ de su negocio. No hay que copiarlo de otro servicio.

**Publicar.** Se inyecta el puerto `EventPublisher` y se llama a `publish(tipo, versión, datos)` **dentro de la transacción del cambio**; fuera de ella falla. El evento se guarda en la tabla `outbox` junto con el cambio, y `OutboxRelay` lo envía después, en orden, con confirmación de RabbitMQ. Si RabbitMQ está caído, el evento espera en la tabla. Ejemplo: `NoteService` publica `template.note.created`.

**Escuchar.** Se crea un bean que implemente `EventHandler<T>`, con el tipo que atiende y la clase de sus datos. `EventListener` lee la cola del servicio y se lo entrega a su handler. Cada evento se aplica **una sola vez**:

| Caso | Qué pasa |
|---|---|
| El mismo evento llega dos veces | `processed_event` lo reconoce por su `id` y no se aplica de nuevo |
| Llega dos veces al mismo tiempo | El `id` es clave primaria y se inserta primero: la segunda transacción espera a la primera y no aplica nada |
| El servicio cae después del commit y antes del *ack* | Al reentregarse, ya está en `processed_event` |
| El handler falla | Toda la transacción se deshace; se reintenta tras 1 s, 5 s y 30 s, y luego va a `<cola>.dlq` |
| No se puede leer como evento | Va directo a `<cola>.dlq` |

`EventsTest` prueba cada caso contra un PostgreSQL y un RabbitMQ reales (Testcontainers).

**Configuración** (variables de entorno del despliegue):

| Variable | Para qué |
|---|---|
| `EVENTS_ENABLED` | `true` para enviar el outbox y escuchar. Apagado (por defecto), los eventos esperan en el outbox |
| `EVENTS_QUEUE` | La cola del servicio; vacía si no escucha nada |
| `RABBITMQ_HOST`, `RABBITMQ_VHOST` (`erre`), `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD` | El RabbitMQ del negocio y el usuario del servicio, desde OpenBao |
| `ERRE_BUSINESS` | El negocio, escrito en cada evento (`erre-dev`) |

El servicio **no declara** exchanges, colas ni bindings: los crea Messaging Topology Operator desde `erre-deploy`. Si falta la cola, el servicio no arranca.

## El ejemplo `notes`

Crear, ver y listar notas: contrato, dominio (`Note`), caso de uso (`NoteService`), puerto (`NoteRepository`), REST (`NoteController`), JPA (`NoteEntity`), Flyway (`V1__notes.sql`) y pruebas de cada capa. Sirve de referencia para el primer recurso del servicio, y se borra cuando ese recurso existe.

## Cambiar la plantilla

Igual que cualquier repo de erre: rama `feature/*`, PR con squash a `develop`, los 5 checks en verde. Los servicios ya creados **no** reciben los cambios de la plantilla: si un cambio les sirve, se lleva a cada uno con su propio PR.

## Licencia
[AGPL-3.0](LICENSE).
