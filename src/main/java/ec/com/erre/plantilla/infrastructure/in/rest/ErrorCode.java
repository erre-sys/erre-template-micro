package ec.com.erre.plantilla.infrastructure.in.rest;

/**
 * Stable error identifiers for clients (contract: {@code Problem.code}). Titles and details are in
 * {@code messages.properties}, under {@code problem.<CODE>.title} and {@code
 * problem.<CODE>.detail}.
 */
enum ErrorCode {
    VALIDATION_FAILED,
    NOTE_NOT_FOUND,
    FORBIDDEN,
    UNSUPPORTED_MEDIA_TYPE
}
