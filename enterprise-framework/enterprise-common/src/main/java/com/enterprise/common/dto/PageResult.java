package com.enterprise.common.dto;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * Generic paginated result.
 */
@Data
@Accessors(chain = true)
public class PageResult<T> implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private long total;
    private int page;
    private int size;
    private int pages;
    private List<T> records;

    public static <T> PageResult<T> of(List<T> records, long total, int page, int size) {
        return new PageResult<T>()
                .setRecords(records)
                .setTotal(total)
                .setPage(page)
                .setSize(size)
                .setPages(size == 0 ? 0 : (int) Math.ceil((double) total / size));
    }

    public static <T> PageResult<T> empty(int page, int size) {
        return of(Collections.emptyList(), 0L, page, size);
    }

    public boolean hasNext() {
        return page < pages;
    }
}
