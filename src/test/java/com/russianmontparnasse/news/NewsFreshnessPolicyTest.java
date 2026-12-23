package com.russianmontparnasse.news;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class NewsFreshnessPolicyTest {

    private static final Instant NOW =
            Instant.parse("2026-12-23T12:00:00Z");

    private static final LocalDate SOURCE_START_DATE =
            LocalDate.of(2026, 12, 1);

    @Test
    void shouldAcceptRecentArticle() {
        Instant publishedDate = Instant.parse("2026-12-22T10:00:00Z");

        assertTrue(NewsFreshnessPolicy.isEligibleForImport(
                publishedDate, SOURCE_START_DATE, NOW
        ));
    }

    @Test
    void shouldRejectOutdatedArticle() {
        Instant publishedDate = Instant.parse("2026-12-10T10:00:00Z");

        assertFalse(NewsFreshnessPolicy.isEligibleForImport(
                publishedDate, SOURCE_START_DATE, NOW
        ));
    }

    @Test
    void shouldRejectArticlePublishedBeforeSourceStartDate() {
        Instant publishedDate = Instant.parse("2026-12-22T10:00:00Z");

        assertFalse(NewsFreshnessPolicy.isEligibleForImport(
                publishedDate, LocalDate.of(2026, 12, 23), NOW
        ));
    }

    @Test
    void shouldRejectArticleWithoutPublishedDate() {
        assertFalse(NewsFreshnessPolicy.isEligibleForImport(
                null, SOURCE_START_DATE, NOW
        ));
    }

    @Test
    void shouldRejectFutureArticle() {
        Instant publishedDate = Instant.parse("2026-12-24T10:00:00Z");

        assertFalse(NewsFreshnessPolicy.isEligibleForImport(
                publishedDate, SOURCE_START_DATE, NOW
        ));
    }

    @Test
    void shouldAcceptArticleAtFreshnessBoundary() {
        Instant publishedDate = Instant.parse("2026-12-16T23:00:00Z");

        assertTrue(NewsFreshnessPolicy.isEligibleForImport(
                publishedDate, SOURCE_START_DATE, NOW
        ));
    }

    @Test
    void shouldAcceptArticleAtSourceStartBoundary() {
        Instant publishedDate = Instant.parse("2026-12-22T23:00:00Z");

        assertTrue(NewsFreshnessPolicy.isEligibleForImport(
                publishedDate, LocalDate.of(2026, 12, 23), NOW
        ));
    }
}