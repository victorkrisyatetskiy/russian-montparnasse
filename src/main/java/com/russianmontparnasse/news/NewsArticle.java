package com.russianmontparnasse.news;

public record NewsArticle(
        String title,
        String link,
        String publishedDate,
        NewsSource source
) {
}
