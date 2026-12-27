package com.mahra.shared.domain;

/** Bounded pagination request: page is zero-based and size is clamped to 1..50. */
public record PageQuery(int page, int size) {
    public static final int MAX_SIZE = 50;

    public PageQuery {
        page = Math.max(0, page);
        size = Math.min(MAX_SIZE, Math.max(1, size));
    }

    public static PageQuery of(Integer page, Integer size) {
        return new PageQuery(page == null ? 0 : page, size == null ? 20 : size);
    }
}
