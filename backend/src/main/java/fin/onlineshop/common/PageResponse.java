package fin.onlineshop.common;

import org.springframework.data.domain.Page;

import java.util.List;

// Isti oblik za sve liste koje idu stranicu po stranicu
public record PageResponse<T>(List<T> items, int page, int size, long totalItems, int totalPages) {

    public static <T> PageResponse<T> of(Page<T> page)
    {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(), page.getTotalElements(), page.getTotalPages());
    }
}
