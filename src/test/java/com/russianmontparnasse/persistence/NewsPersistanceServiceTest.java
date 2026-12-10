package com.russianmontparnasse.persistence;

import com.russianmontparnasse.news.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NewsPersistenceServiceTest {

    private final NewsArticleRepository newsArticleRepository = mock(NewsArticleRepository.class);
    private final NewsPersistenceService newsPersistenceService = new NewsPersistenceService(newsArticleRepository);

    @Test
    void testOnlyNewArticlesAreSaved() {
        NewsArticle oldArticle = new NewsArticle("Existing Title", "http://existing-link.com", Instant.parse("2023-10-14T22:00:00Z"), NewsSource.SERVICE_PUBLIC);
        NewsArticle newArticle = new NewsArticle("New Title", "http://new-link.com", Instant.parse("2023-10-15T22:00:00Z"), NewsSource.SERVICE_PUBLIC);
        when(newsArticleRepository.existsByLink("http://existing-link.com")).thenReturn(true);
        when(newsArticleRepository.existsByLink("http://new-link.com")).thenReturn(false);

        newsPersistenceService.saveNews(List.of(oldArticle, newArticle));

        ArgumentCaptor<NewsArticleEntity> captor = ArgumentCaptor.forClass(NewsArticleEntity.class);
        verify(newsArticleRepository, times(1)).save(captor.capture());
        NewsArticleEntity savedEntity = captor.getValue();

        assertEquals("New Title", savedEntity.getTitle());
        assertEquals("http://new-link.com", savedEntity.getLink());
        assertEquals(Instant.parse("2023-10-15T22:00:00Z"), savedEntity.getPublishedDate());
    }

    @Test
    void testEmptyList() {
        newsPersistenceService.saveNews(List.of());
        verifyNoInteractions(newsArticleRepository);
    }

    @Test
    void testNullInput() {
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> newsPersistenceService.saveNews(null));
        assertEquals("Articles list cannot be null", exception.getMessage());
    }

    @Test
    void testInputListIsNotModified() {
        List<NewsArticle> originalList = new ArrayList<>();
        originalList.add(new NewsArticle("Title", "http://link.com", Instant.parse("2023-10-16T22:00:00Z"), NewsSource.SERVICE_PUBLIC));
        List<NewsArticle> copy = new ArrayList<>(originalList);

        newsPersistenceService.saveNews(originalList);

        assertEquals(copy, originalList);
    }

    @Test
    void shouldUpdateArticleStatus() {
        NewsArticleEntity entity = new NewsArticleEntity(
                "Test article",
                "https://example.com/article",
                Instant.parse("2026-09-14T22:00:00Z")
        , NewsSource.SERVICE_PUBLIC);
        when(newsArticleRepository.findByLink("https://example.com/article")).thenReturn(Optional.of(entity));

        newsPersistenceService.updateStatus("https://example.com/article", NewsProcessingStatus.PROCESSED);

        assertEquals(NewsProcessingStatus.PROCESSED, entity.getStatus());
    }

    @Test
    void shouldFindArticleByStatus() {
        NewsArticleEntity entity = new NewsArticleEntity(
                "Failed article",
                "https://example.com/article",
                Instant.parse("2026-09-14T22:00:00Z")
        , NewsSource.SERVICE_PUBLIC);

        entity.setStatus(NewsProcessingStatus.FAILED);

        when(newsArticleRepository.findByStatus(NewsProcessingStatus.FAILED)).thenReturn(List.of(entity));

        List<NewsArticle> result = newsPersistenceService.findByStatus(NewsProcessingStatus.FAILED);

        assertEquals(1, result.size());
        assertEquals("Failed article", result.get(0).title());
        assertEquals("https://example.com/article", result.get(0).link());
        assertEquals( Instant.parse("2026-09-14T22:00:00Z"), result.get(0).publishedDate());

        verify(newsArticleRepository).findByStatus(NewsProcessingStatus.FAILED);
    }

    @Test
    void shouldFindProcessedNotPublishedArticleById() {
        NewsArticleEntity entity = new NewsArticleEntity(
                "French title",
                "https://example.com/article",
                Instant.parse("2026-09-22T22:00:00Z")
        , NewsSource.SERVICE_PUBLIC);

        entity.setStatus(NewsProcessingStatus.PROCESSED);
        entity.setRelevant(true);
        entity.setPublished(false);
        entity.setCategory(NewsCategory.HEALTHCARE);
        entity.setRussianTitle("Русский заголовок");
        entity.setRussianSummary("Русский текст новости");
        entity.setKeyPoint("Главное для читателя");

        when(newsArticleRepository.findById(284L)).thenReturn(Optional.of(entity));

        ProcessedNewsArticle result = newsPersistenceService.findProcessedNotPublishedById(284L);

        assertEquals("French title", result.article().title());
        assertEquals("https://example.com/article", result.article().link());
        assertEquals(Instant.parse("2026-09-22T22:00:00Z"), result.article().publishedDate());
        assertEquals("Русский заголовок", result.summary().title());
        assertEquals("Русский текст новости", result.summary().summary());
        assertEquals("Главное для читателя", result.summary().keyPoint());

        assertEquals(
                NewsCategory.HEALTHCARE,
                result.category()
        );

        verify(newsArticleRepository).findById(284L);
    }

    @Test
    void shouldRejectAlreadyPublishedArticle() {
        NewsArticleEntity entity = new NewsArticleEntity(
                "French title",
                "https://example.com/article",
                Instant.parse("2026-09-22T22:00:00Z")
        , NewsSource.SERVICE_PUBLIC);

        entity.setStatus(NewsProcessingStatus.PROCESSED);
        entity.setRelevant(true);
        entity.setPublished(true);

        when(newsArticleRepository.findById(284L))
                .thenReturn(Optional.of(entity));

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> newsPersistenceService.findProcessedNotPublishedById(284L)
        );

        assertEquals(
                "Article is already published: 284",
                exception.getMessage()
        );
    }

    @Test
    void shouldReturnEmptyWhenNoUnpublishedArticles(){
        when(newsArticleRepository.findRecentUnpublished(eq(NewsProcessingStatus.PROCESSED),
                any(Instant.class),
                any(Pageable.class)))
                .thenReturn(List.of());

        Optional<ProcessedNewsArticle> result = newsPersistenceService.findNextUnpublished();

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnNextUnpublishedArticle() {
        NewsArticleEntity entity = new NewsArticleEntity();
        entity.setSource(NewsSource.SERVICE_PUBLIC);

        entity.setTitle("French news");
        entity.setLink("https://example.com/article");
        entity.setPublishedDate(Instant.parse("2026-10-13T22:00:00Z"));
        entity.setRussianTitle("Новость на русском");
        entity.setRussianSummary("Подробное описание новости");
        entity.setKeyPoint("Главный вывод");
        entity.setCategory(NewsCategory.OTHER);

        when(newsArticleRepository.findRecentUnpublished(
                eq(NewsProcessingStatus.PROCESSED),
                any(Instant.class),
                any(Pageable.class)
        )).thenReturn(List.of(entity));

        Optional<ProcessedNewsArticle> result =
                newsPersistenceService.findNextUnpublished();

        assertTrue(result.isPresent());

        ProcessedNewsArticle processed = result.get();

        assertEquals("French news", processed.article().title());
        assertEquals("https://example.com/article", processed.article().link());
        assertEquals(Instant.parse("2026-10-13T22:00:00Z"), processed.article().publishedDate());
        assertEquals(NewsSource.SERVICE_PUBLIC, processed.article().source());
        assertEquals("Новость на русском", processed.summary().title());
        assertEquals("Подробное описание новости", processed.summary().summary());
        assertEquals("Главный вывод", processed.summary().keyPoint());
        assertEquals(NewsCategory.OTHER, processed.category());

        ZoneId parisZone = ZoneId.of("Europe/Paris");

        Instant expectedMinDate = LocalDate.now(parisZone)
                .minusDays(6)
                .atStartOfDay(parisZone)
                .toInstant();

        verify(newsArticleRepository).findRecentUnpublished(
                eq(NewsProcessingStatus.PROCESSED),
                eq(expectedMinDate),
                eq(PageRequest.of(0, 1))
        );
    }

}
