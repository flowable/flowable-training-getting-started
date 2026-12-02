package com.flowable.training.flowcrm.rest;

import java.util.Objects;
import java.util.stream.Stream;

/** Tiny helpers for the in-memory search filters of the list endpoints. */
final class Filters {

    private Filters() {
    }

    /** True when no filter is given, or the value equals it. */
    static boolean eq(Object filter, Object value) {
        return filter == null || Objects.equals(filter, value);
    }

    /** True when no search text is given, or one of the values contains it, ignoring case. */
    static boolean contains(String searchText, String... values) {
        if (searchText == null || searchText.isEmpty()) {
            return true;
        }
        String needle = searchText.toLowerCase();
        return Stream.of(values).anyMatch(v -> v != null && v.toLowerCase().contains(needle));
    }
}
