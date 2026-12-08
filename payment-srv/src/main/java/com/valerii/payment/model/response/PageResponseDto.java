package com.valerii.payment.model.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.util.List;

@Data
@Builder
@AllArgsConstructor
public class PageResponseDto<T> {
    private final Integer size;
    private final Integer page;
    private final Long totalElements;
    private final Long totalPages;
    private final Boolean hasNext;
    private final Boolean hasPrevious;
    private final List<T> content;
}
