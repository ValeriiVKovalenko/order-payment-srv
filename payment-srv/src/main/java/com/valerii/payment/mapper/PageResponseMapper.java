package com.valerii.payment.mapper;

import com.valerii.payment.model.domain.PageData;
import com.valerii.payment.model.response.PageResponseDto;

import java.util.function.Function;


public final class PageResponseMapper {
    private PageResponseMapper() {
    }

    public static <S, T> PageResponseDto<T> toResponseDto(PageData<S> page, Function<S, T> mapper) {
        return PageResponseDto.<T>builder()
                .content(page.getContent().stream().map(mapper).toList())
                .page(page.getPage())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .hasNext(page.getHasNext())
                .hasPrevious(page.getHasPrevious())
                .build();
    }

}
