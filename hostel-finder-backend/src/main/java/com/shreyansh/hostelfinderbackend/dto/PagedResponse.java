package com.shreyansh.hostelfinderbackend.dto;

import lombok.Data;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;

@Data
public class PagedResponse<T> {

    private List<T> content;
    private int currentPage;
    private int pageSize;
    private long totalElements;
    private int totalPages;
    private boolean first;
    private boolean last;

    // Static factory: converts a Page<S> into a PagedResponse<T>
    // using a mapper function to transform each element.
    //
    // Example usage:
    //   PagedResponse.of(hostelPage, HostelResponse::from)
    //
    // S = source type (entity), T = target type (DTO)
    public static <S, T> PagedResponse<T> of(Page<S> page, Function<S, T> mapper) {
        PagedResponse<T> response = new PagedResponse<>();
        response.setContent(
                page.getContent()
                        .stream()
                        .map(mapper)
                        .collect(Collectors.toList())
        );
        response.setCurrentPage(page.getNumber());
        response.setPageSize(page.getSize());
        response.setTotalElements(page.getTotalElements());
        response.setTotalPages(page.getTotalPages());
        response.setFirst(page.isFirst());
        response.setLast(page.isLast());
        return response;
    }
}