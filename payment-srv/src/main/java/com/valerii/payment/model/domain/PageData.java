package com.valerii.payment.model.domain;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
public class PageData<T> {

    private final Integer size;
    private final Integer page;
    private final Long totalElements;
    private final Long totalPages;
    private final Boolean hasNext;
    private final Boolean hasPrevious;
    private final List<T> content;

    public static <T> PageData<T> of(List<T> content, Integer size, Integer page, Long totalElements) {
        long totalPages = (totalElements + size - 1) / size;

        return PageData.<T>builder()
                .content(content)
                .size(size)
                .page(page)
                .totalElements(totalElements)
                .totalPages(totalPages)
                .hasNext(page < totalPages - 1)
                .hasPrevious(page > 0)
                .build();
    }
}