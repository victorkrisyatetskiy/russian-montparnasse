package com.russianmontparnasse.news;

import com.russianmontparnasse.rss.RssItem;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class NewsMapperTest {

    private final NewsMapper newsMapper = new NewsMapper(new NewsDateNormalizer());

    @Test
    void shouldMapAllFieldsCorrectly() {
        // Given
        String title = "Some News Title";
        String link = "https://news.example.com/article";
        String publishedDate = "2023-11-01T12:00:00Z";

        RssItem rssItem = new RssItem(title, link, publishedDate);

        // When
        NewsArticle newsArticle = newsMapper.mapToNewsArticle(
                rssItem, NewsSource.SERVICE_PUBLIC);

        // Then
        assertNotNull(newsArticle);
        assertEquals(title, newsArticle.title());
        assertEquals(link, newsArticle.link());
        assertEquals(Instant.parse(publishedDate), newsArticle.publishedDate());
        assertEquals(NewsSource.SERVICE_PUBLIC, newsArticle.source());
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenRssItemIsNull() {
        // When
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> newsMapper.mapToNewsArticle(
                        (RssItem) null, NewsSource.SERVICE_PUBLIC)
        );

        // Then
        assertEquals("RssItem cannot be null", exception.getMessage());
    }

    @Test
    void shouldMapRssItemWithInseeSource() {
        RssItem rssItem = new RssItem(
                "INSEE article",
                "https://www.insee.fr/fr/statistiques/123",
                "Tue, 08 Dec 2026 16:00:00 GMT"
        );

        NewsArticle newsArticle = newsMapper.mapToNewsArticle(
                rssItem,
                NewsSource.INSEE
        );

        assertEquals(NewsSource.INSEE, newsArticle.source());

        assertEquals(
                Instant.parse("2026-12-08T16:00:00Z"),
                newsArticle.publishedDate()
        );
    }

    @Test
    void shouldThrowExceptionWhenSourceIsNull() {
        RssItem rssItem = new RssItem(
                "Test article",
                "https://example.com/article",
                "2026-12-09"
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> newsMapper.mapToNewsArticle(rssItem, null)
        );
    }

    @Test
    void shouldMapArticleWithInvalidPublishedDate() {
        RssItem rssItem = new RssItem(
                "Test article",
                "https://example.com/article",
                "invalid-date"
        );

        NewsArticle newsArticle = newsMapper.mapToNewsArticle(
                rssItem,
                NewsSource.SERVICE_PUBLIC
        );

        assertNotNull(newsArticle);
        assertNull(newsArticle.publishedDate());
    }
}