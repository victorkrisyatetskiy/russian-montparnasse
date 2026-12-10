package com.russianmontparnasse.news;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NewsDateNormalizerTest {

    private final NewsDateNormalizer normalizer =
            new NewsDateNormalizer();

    @ParameterizedTest
    @CsvSource(value = {
            "2026-12-08T17:00:00+01:00 | 2026-12-08T16:00:00Z",
            "Tue, 08 Dec 2026 16:00:00 GMT | 2026-12-08T16:00:00Z",
            "2026-12-08T16:00:00Z | 2026-12-08T16:00:00Z",
            "2026-12-08 | 2026-12-07T23:00:00Z",
            "2026-07-15 | 2026-07-14T22:00:00Z",
            "2026-07-15T12:00:00+02:00 | 2026-07-15T10:00:00Z"
    }, delimiter = '|')
    void shouldNormalizeValidDates(String input, String expected) {
        Instant result = normalizer.normalize(input);

        assertEquals(Instant.parse(expected), result);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            "   ",
            "invalid-date",
            "2026-13-01",
            "2026-02-30"
    })
    void shouldReturnNullForInvalidDates(String input) {
        assertNull(normalizer.normalize(input));
    }
}