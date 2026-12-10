package com.russianmontparnasse.news;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

@Component
public class NewsDateNormalizer {

    private static final ZoneId PARIS_ZONE =
            ZoneId.of("Europe/Paris");

    public Instant normalize(String publishedDate) {
        if (publishedDate == null || publishedDate.isBlank()) {
            return null;
        }

        String value = publishedDate.trim();

        // ISO 8601
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ignored) {
        }

        // RFC 1123
        try {
            return ZonedDateTime.parse(
                    value,
                    DateTimeFormatter.RFC_1123_DATE_TIME
            ).toInstant();
        } catch (DateTimeParseException ignored) {
        }

        // Date without time
        try {
            return LocalDate.parse(value)
                    .atStartOfDay(PARIS_ZONE)
                    .toInstant();
        } catch (DateTimeParseException ignored) {
        }

        return null;
    }
}
