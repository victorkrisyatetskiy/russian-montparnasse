package com.russianmontparnasse.persistence;

import com.russianmontparnasse.news.NewsProcessingStatus;
import com.russianmontparnasse.news.NewsSource;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.TestPropertySource;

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
        olderArticle.setPublishedDate("2026-10-12T00:00:00+02:00");
        olderArticle.setStatus(NewsProcessingStatus.PROCESSED);
        olderArticle.setRelevant(true);
        olderArticle.setPublished(false);

        NewsArticleEntity newerArticle = createArticle();

        newerArticle.setTitle("NewerNews");
        newerArticle.setLink("https://example.com/newer");
        newerArticle.setPublishedDate("2026-10-16T00:00:00+02:00");
        newerArticle.setStatus(NewsProcessingStatus.PROCESSED);
        newerArticle.setRelevant(true);
        newerArticle.setPublished(false);

        newsArticleRepository.save(olderArticle);
        newsArticleRepository.save(newerArticle);

        List<NewsArticleEntity> result = newsArticleRepository.findRecentUnpublished(
                NewsProcessingStatus.PROCESSED,
                "2026-10-10",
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
        outdatedArticle.setPublishedDate("2026-10-09T00:00:00+02:00");
        outdatedArticle.setStatus(NewsProcessingStatus.PROCESSED);
        outdatedArticle.setRelevant(true);
        outdatedArticle.setPublished(false);

        newsArticleRepository.save(outdatedArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        "2026-10-10",
                        PageRequest.of(0, 1)
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldExcludePublishedArticles() {
        NewsArticleEntity publishedArticle = createArticle();

        publishedArticle.setTitle("PublishedNews");
        publishedArticle.setLink("https://example.com/published");
        publishedArticle.setPublishedDate("2026-10-16T00:00:00+02:00");
        publishedArticle.setStatus(NewsProcessingStatus.PROCESSED);
        publishedArticle.setRelevant(true);
        publishedArticle.setPublished(true);

        newsArticleRepository.save(publishedArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        "2026-10-10",
                        PageRequest.of(0, 1)
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldExcludeIrrelevantArticles() {
        NewsArticleEntity irrelevantArticle = createArticle();

        irrelevantArticle.setTitle("IrrelevantNews");
        irrelevantArticle.setLink("https://example.com/irrelevant");
        irrelevantArticle.setPublishedDate("2026-10-16T00:00:00+02:00");
        irrelevantArticle.setStatus(NewsProcessingStatus.PROCESSED);
        irrelevantArticle.setRelevant(false);
        irrelevantArticle.setPublished(false);

        newsArticleRepository.save(irrelevantArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        "2026-10-10",
                        PageRequest.of(0, 1)
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldExcludeUnprocessedArticles() {
        NewsArticleEntity unprocessedArticle = createArticle();
        unprocessedArticle.setTitle("UnprocessedNews");
        unprocessedArticle.setLink("https://example.com/unprocessed");
        unprocessedArticle.setPublishedDate("2026-10-16T00:00:00+02:00");
        unprocessedArticle.setStatus(NewsProcessingStatus.NEW);
        unprocessedArticle.setRelevant(true);
        unprocessedArticle.setPublished(false);

        newsArticleRepository.save(unprocessedArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        "2026-10-10",
                        PageRequest.of(0, 1)
                );

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldIncludeArticlePublishedOnMinDate() {
        NewsArticleEntity boundaryArticle = createArticle();

        boundaryArticle.setTitle("BoundaryNews");
        boundaryArticle.setLink("https://example.com/boundary");
        boundaryArticle.setPublishedDate("2026-10-10T00:00:00+02:00");
        boundaryArticle.setStatus(NewsProcessingStatus.PROCESSED);
        boundaryArticle.setRelevant(true);
        boundaryArticle.setPublished(false);

        newsArticleRepository.save(boundaryArticle);

        List<NewsArticleEntity> result =
                newsArticleRepository.findRecentUnpublished(
                        NewsProcessingStatus.PROCESSED,
                        "2026-10-10",
                        PageRequest.of(0, 1)
                );

        assertEquals(1, result.size());
        assertEquals(boundaryArticle.getLink(), result.get(0).getLink());
    }

    @Test
    void shouldSaveAndReadArticleSource() {
        NewsArticleEntity entity = new NewsArticleEntity(
                "INSEE article",
                "https://www.insee.fr/fr/statistiques/123",
                "2026-12-09",
                NewsSource.INSEE
        );

        NewsArticleEntity saved = newsArticleRepository.saveAndFlush(entity);

        entityManager.clear();

        NewsArticleEntity found = newsArticleRepository.findById(saved.getId())
                .orElseThrow();

        assertEquals(NewsSource.INSEE, found.getSource());
    }

    private NewsArticleEntity createArticle() {
        NewsArticleEntity article = new NewsArticleEntity();
        article.setSource(NewsSource.SERVICE_PUBLIC);
        return article;
    }

}
