package com.russianmontparnasse.news;

import java.time.Instant;

public record NewsArticle(
        String title,
        String link,
        Instant publishedDate,
        NewsSource source
) {
}
