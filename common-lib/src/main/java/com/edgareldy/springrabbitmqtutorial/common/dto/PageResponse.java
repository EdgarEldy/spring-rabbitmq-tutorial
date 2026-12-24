package com.edgareldy.springrabbitmqtutorial.common.dto;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Generic paginated content DTO used as the {@code data} payload of
 * {@link ApiResponse} on every list endpoint, instead of a plain list.
 * <p>
 * Created edgar.muhamyangabo on 12/23/26
 * Author : edgar.muhamyangabo
 * Date : 12/23/26
 * Project : spring-rabbitmq-tutorial
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
