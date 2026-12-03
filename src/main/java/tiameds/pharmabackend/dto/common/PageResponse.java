package tiameds.pharmabackend.dto.common;

import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;

// One page of a list endpoint. page is zero-based, matching the request.
@Data
@AllArgsConstructor
public class PageResponse<T> {

    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 100;

    private List<T> content;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;


    public static <T> PageResponse<T> of(Page<?> page, List<T> content) {

        return new PageResponse<>(
                content,
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages());
    }


    // A negative page is read as the first page; size falls back to the
    // default when missing and is capped so one call cannot pull everything.
    public static Pageable request(int page, int size, Sort sort) {

        int safeSize = size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);

        return PageRequest.of(Math.max(page, 0), safeSize, sort);
    }
}
