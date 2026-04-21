package com.goatweddings.common.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Standard paginated response wrapper for list endpoints.
 * Provides pagination metadata along with the content.
 *
 * @param <T> the type of elements in the response
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PagedResponse<T> {

    /**
     * The list of items in the current page.
     */
    private List<T> content;

    /**
     * Current page number (0-indexed).
     */
    private int page;

    /**
     * Number of items per page.
     */
    private int size;

    /**
     * Total number of elements across all pages.
     */
    private long totalElements;

    /**
     * Total number of pages.
     */
    private int totalPages;

    /**
     * Whether this is the first page.
     */
    private boolean first;

    /**
     * Whether this is the last page.
     */
    private boolean last;

    /**
     * Whether there is a next page.
     */
    private boolean hasNext;

    /**
     * Whether there is a previous page.
     */
    private boolean hasPrevious;

    /**
     * Number of elements in the current page.
     */
    private int numberOfElements;

    /**
     * Whether the current page is empty.
     */
    private boolean empty;

    // ==================== Factory Methods ====================

    /**
     * Creates a PagedResponse from a Spring Data Page object.
     *
     * @param page the Spring Data Page
     * @param <T>  the type of elements
     * @return PagedResponse containing pagination info and content
     */
    public static <T> PagedResponse<T> of(Page<T> page) {
        return PagedResponse.<T>builder()
                .content(page.getContent())
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .hasNext(page.hasNext())
                .hasPrevious(page.hasPrevious())
                .numberOfElements(page.getNumberOfElements())
                .empty(page.isEmpty())
                .build();
    }

    /**
     * Creates a PagedResponse from a Spring Data Page with content transformation.
     * Useful for converting entities to DTOs.
     *
     * @param page      the Spring Data Page
     * @param converter function to convert each element
     * @param <T>       the source type
     * @param <R>       the target type
     * @return PagedResponse with converted content
     */
    public static <T, R> PagedResponse<R> of(Page<T> page, Function<T, R> converter) {
        List<R> convertedContent = page.getContent().stream()
                .map(converter)
                .collect(Collectors.toList());

        return PagedResponse.<R>builder()
                .content(convertedContent)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .hasNext(page.hasNext())
                .hasPrevious(page.hasPrevious())
                .numberOfElements(page.getNumberOfElements())
                .empty(page.isEmpty())
                .build();
    }

    /**
     * Creates an empty PagedResponse.
     *
     * @param page the requested page number
     * @param size the requested page size
     * @param <T>  the type of elements
     * @return empty PagedResponse
     */
    public static <T> PagedResponse<T> empty(int page, int size) {
        return PagedResponse.<T>builder()
                .content(List.of())
                .page(page)
                .size(size)
                .totalElements(0)
                .totalPages(0)
                .first(true)
                .last(true)
                .hasNext(false)
                .hasPrevious(false)
                .numberOfElements(0)
                .empty(true)
                .build();
    }

    /**
     * Creates a PagedResponse from a list (single page, no actual pagination).
     * Useful for small datasets that don't need real pagination.
     *
     * @param content the list of items
     * @param <T>     the type of elements
     * @return PagedResponse containing all items as a single page
     */
    public static <T> PagedResponse<T> ofList(List<T> content) {
        int size = content.size();
        return PagedResponse.<T>builder()
                .content(content)
                .page(0)
                .size(size)
                .totalElements(size)
                .totalPages(size > 0 ? 1 : 0)
                .first(true)
                .last(true)
                .hasNext(false)
                .hasPrevious(false)
                .numberOfElements(size)
                .empty(content.isEmpty())
                .build();
    }

    /**
     * Creates a PagedResponse with manual pagination parameters.
     *
     * @param content       the list of items for current page
     * @param page          current page number (0-indexed)
     * @param size          page size
     * @param totalElements total number of elements
     * @param <T>           the type of elements
     * @return PagedResponse with the given parameters
     */
    public static <T> PagedResponse<T> of(List<T> content, int page, int size, long totalElements) {
        int totalPages = size > 0 ? (int) Math.ceil((double) totalElements / size) : 0;
        boolean isFirst = page == 0;
        boolean isLast = page >= totalPages - 1;

        return PagedResponse.<T>builder()
                .content(content)
                .page(page)
                .size(size)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .first(isFirst)
                .last(isLast)
                .hasNext(!isLast && totalPages > 0)
                .hasPrevious(!isFirst)
                .numberOfElements(content.size())
                .empty(content.isEmpty())
                .build();
    }

    // ==================== Utility Methods ====================

    /**
     * Transforms the content of this PagedResponse using the given converter.
     *
     * @param converter function to convert each element
     * @param <R>       the target type
     * @return new PagedResponse with converted content
     */
    public <R> PagedResponse<R> map(Function<T, R> converter) {
        List<R> convertedContent = this.content.stream()
                .map(converter)
                .collect(Collectors.toList());

        return PagedResponse.<R>builder()
                .content(convertedContent)
                .page(this.page)
                .size(this.size)
                .totalElements(this.totalElements)
                .totalPages(this.totalPages)
                .first(this.first)
                .last(this.last)
                .hasNext(this.hasNext)
                .hasPrevious(this.hasPrevious)
                .numberOfElements(this.numberOfElements)
                .empty(this.empty)
                .build();
    }
}
