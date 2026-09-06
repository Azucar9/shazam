package com.shzm.common.dto;

import java.util.List;

public record PageResponse<T>(
        List<T> content,
        PageMetadata page
) {
    public record PageMetadata(
            int number,
            int size,
            long totalElements,
            int totalPages
    ) {}

    public static <T> PageResponse<T> of(List<T> content, int number, int size, long totalElements) {
        int totalPages = size == 0 ? 1 : (int) Math.ceil((double) totalElements / (double) size);
        return new PageResponse<>(
                content,
                new PageMetadata(number, size, totalElements, totalPages)
        );
    }
}
