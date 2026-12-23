package com.russianmontparnasse.news;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

public final class NewsFreshnessPolicy {

    private static final ZoneId PARIS_ZONE =
            ZoneId.of("Europe/Paris");

    private static final int FRESHNESS_DAYS = 7;

    private NewsFreshnessPolicy() {
    }

    public static Instant minimumPublishedDate(Instant now) {
        return LocalDate.ofInstant(now, PARIS_ZONE)
                .minusDays(FRESHNESS_DAYS - 1)
                .atStartOfDay(PARIS_ZONE)
                .toInstant();
    }

    public static boolean isEligibleForImport(
            Instant publishedDate,
            LocalDate sourceStartDate,
            Instant now
    ) {
        if (publishedDate == null) {
            return false;
        }

        Instant sourceStart = sourceStartDate
                .atStartOfDay(PARIS_ZONE)
                .toInstant();

        Instant minDate = minimumPublishedDate(now);

        return !publishedDate.isBefore(sourceStart)
                && !publishedDate.isBefore(minDate)
                && !publishedDate.isAfter(now);
    }
}