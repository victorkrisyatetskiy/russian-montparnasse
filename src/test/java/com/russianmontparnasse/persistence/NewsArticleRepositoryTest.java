package com.russianmontparnasse.persistence;

import com.russianmontparnasse.news.NewsProcessingStatus;
import com.russianmontparnasse.news.NewsSource;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DataJpaTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:news_repository_test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
public class NewsArticleRepositoryTest {
    @Autowired
    private NewsArticleRepository newsArticleRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void shouldFindMostRecentUnpublishedArticle() {
        NewsArticleEntity olderArticle = createArticle();

        olderArticle.setTitle("OlderNews");
        olderArticle.setLink("https://example.com/older");
        olderArticle.setPublishedDate(
                OffsetDateTime.parse("2026-10-12T00:00:00+02:00")
                        .toInstant()
        );
        olderArticle.setStatus(NewsProcessingStatus.PROCESSED);
        olderArticle.setRelevant(true);
        olderArticle.setPublished(false);

        NewsArticleEntity newerArticle = createArticle();

        newerArticle.setTitle("NewerNews");
        newerArticle.setLink("https://example.com/newer");
        newerArticle.setPublishedDate(OffsetDateTime.parse("2026-10-16T00:00:00+02:00").toInstant());
        newerArticle.setStatus(NewsProcessingStatus.PROCESSED);
        newerArticle.setRelevant(true);
        newerArticle.setPublished(false);

        newsArticleRepository.save(olderArticle);
        newsArticleRepository.save(newerArticle);

        List<NewsArticleEntity> result = newsArticleRepository.findRecentUnpublished(
                NewsProcessingStatus.PROCESSED,
                Instant.parse("2026-10-09T22:00:00Z"),
                PageRequest.of(0, 1)
        );

        assertEquals(1, result.size());
        assertEquals(newerArticle.getLink(), result.get(0).getLink());
    }

    @Test
    void shouldExcludeOutdatedArticles() {
        NewsArticleEntity outdatedArticle = createArticle();

        outdatedArticle.setTitle("OutdatedNews");
        outdatedArticle.setLink("https://example.com/outdated");
        outdatedArticle.setPublishedDate(OffsetDateTime.parse("2026-10-09T00:00:00+02:00").toInstant());
        outdatedArticle.setStatus(NewsProcessingStatus.PROCESSED);
        outdatedArticle.setRelevant(true);
        outdatedArticle.setPublished(false);

        newsArticleRepository.save(outdatedArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        Instant.parse("2026-10-09T22:00:00Z"),
                        PageRequest.of(0, 1)
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldExcludePublishedArticles() {
        NewsArticleEntity publishedArticle = createArticle();

        publishedArticle.setTitle("PublishedNews");
        publishedArticle.setLink("https://example.com/published");
        publishedArticle.setPublishedDate(OffsetDateTime.parse("2026-10-16T00:00:00+02:00").toInstant());
        publishedArticle.setStatus(NewsProcessingStatus.PROCESSED);
        publishedArticle.setRelevant(true);
        publishedArticle.setPublished(true);

        newsArticleRepository.save(publishedArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        Instant.parse("2026-10-09T22:00:00Z"),
                        PageRequest.of(0, 1)
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldExcludeIrrelevantArticles() {
        NewsArticleEntity irrelevantArticle = createArticle();

        irrelevantArticle.setTitle("IrrelevantNews");
        irrelevantArticle.setLink("https://example.com/irrelevant");
        irrelevantArticle.setPublishedDate(OffsetDateTime.parse("2026-10-16T00:00:00+02:00").toInstant());
        irrelevantArticle.setStatus(NewsProcessingStatus.PROCESSED);
        irrelevantArticle.setRelevant(false);
        irrelevantArticle.setPublished(false);

        newsArticleRepository.save(irrelevantArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        Instant.parse("2026-10-09T22:00:00Z"),
                        PageRequest.of(0, 1)
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldExcludeUnprocessedArticles() {
        NewsArticleEntity unprocessedArticle = createArticle();
        unprocessedArticle.setTitle("UnprocessedNews");
        unprocessedArticle.setLink("https://example.com/unprocessed");
        unprocessedArticle.setPublishedDate(OffsetDateTime.parse("2026-10-16T00:00:00+02:00").toInstant());
        unprocessedArticle.setStatus(NewsProcessingStatus.NEW);
        unprocessedArticle.setRelevant(true);
        unprocessedArticle.setPublished(false);

        newsArticleRepository.save(unprocessedArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        Instant.parse("2026-10-09T22:00:00Z"),
                        PageRequest.of(0, 1)
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldIncludeArticlePublishedOnMinDate() {
        NewsArticleEntity boundaryArticle = createArticle();

        boundaryArticle.setTitle("BoundaryNews");
        boundaryArticle.setLink("https://example.com/boundary");
        boundaryArticle.setPublishedDate(OffsetDateTime.parse("2026-10-10T00:00:00+02:00").toInstant());
        boundaryArticle.setStatus(NewsProcessingStatus.PROCESSED);
        boundaryArticle.setRelevant(true);
        boundaryArticle.setPublished(false);

        newsArticleRepository.save(boundaryArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        Instant.parse("2026-10-09T22:00:00Z"),
                        PageRequest.of(0, 1)
                );

        assertEquals(1, result.size());
        assertEquals(boundaryArticle.getLink(), result.get(0).getLink());
    }

    @Test
    void shouldSaveAndReadArticleSourceAndPublishedDate() {
        Instant publishedDate =
                Instant.parse("2026-12-08T23:00:00Z");

        NewsArticleEntity entity = new NewsArticleEntity(
                "INSEE article",
                "https://www.insee.fr/fr/statistiques/123",
                publishedDate,
                NewsSource.INSEE
        );

        NewsArticleEntity saved =
                newsArticleRepository.saveAndFlush(entity);

        entityManager.clear();

        NewsArticleEntity found =
                newsArticleRepository.findById(saved.getId())
                        .orElseThrow();

        assertEquals(NewsSource.INSEE, found.getSource());
        assertEquals(publishedDate, found.getPublishedDate());
    }

    private NewsArticleEntity createArticle() {
        NewsArticleEntity article = new NewsArticleEntity();
        article.setSource(NewsSource.SERVICE_PUBLIC);
        return article;
    }

    @Test
    void shouldExcludeArticlesWithoutPublishedDate() {
        NewsArticleEntity article = createArticle();

        article.setTitle("News without date");
        article.setLink("https://example.com/no-date");
        article.setPublishedDate(null);
        article.setStatus(NewsProcessingStatus.PROCESSED);
        article.setRelevant(true);
        article.setPublished(false);

        newsArticleRepository.save(article);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        Instant.parse("2026-10-09T22:00:00Z"),
                        PageRequest.of(0, 1)
                );

        assertTrue(result.isEmpty());
    }

}
