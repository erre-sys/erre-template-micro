package ec.com.erre.plantilla.infrastructure.messaging;

import tools.jackson.databind.json.JsonMapper;

/**
 * The JSON mapper of the events, apart from the one of the API: it ignores unknown fields, so a
 * publisher may add fields to its events without breaking the services that listen to them.
 */
public record EventMapper(JsonMapper json) {}
