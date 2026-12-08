package ec.com.erre.plantilla.infrastructure.in.rest;

/** Limits from the contract, shared by the request validations. */
final class ApiPatterns {

    /** {@code Size}: default and maximum page size. */
    static final int PAGE_SIZE_DEFAULT = 20;

    static final int PAGE_SIZE_MAX = 100;

    /** Something other than spaces. */
    static final String NOT_BLANK = ".*\\S.*";

    private ApiPatterns() {}
}
