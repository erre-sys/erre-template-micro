package ec.com.erre.plantilla.infrastructure.in.rest;

import ec.com.erre.plantilla.domain.port.ResultPage;
import java.util.List;
import java.util.function.Function;

/**
 * One page of any list (contract: {@code UnitPage}, {@code ItemPage}, {@code SupplierPage}...), the
 * same shape as Spring Data's {@code PagedModel}, so clients share the paging code.
 */
record PageResponse<T>(List<T> content, PageMetadata page) {

    record PageMetadata(int size, int number, long totalElements, int totalPages) {}

    /** The page of the domain, with each element turned into its response. */
    static <D, T> PageResponse<T> of(ResultPage<D> result, Function<D, T> toResponse) {
        return new PageResponse<>(
                result.content().stream().map(toResponse).toList(),
                new PageMetadata(
                        result.size(), result.page(), result.totalElements(), result.totalPages()));
    }
}
