package com.russianmontparnasse.news;

import com.russianmontparnasse.persistence.NewsPersistenceService;
import com.russianmontparnasse.rss.RssFeedReader;
import com.russianmontparnasse.rss.RssItem;
import com.russianmontparnasse.telegram.TelegramMessageFormatter;
import com.russianmontparnasse.telegram.TelegramService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

public class NewsImportServiceTest {

    private final RssFeedReader rssFeedReader = mock(RssFeedReader.class);
    private final NewsMapper newsMapper = mock(NewsMapper.class);
    private final NewsDuplicateFilter newsDuplicateFilter = mock(NewsDuplicateFilter.class);
    private final NewsPersistenceService newsPersistenceService = mock(NewsPersistenceService.class);
    private final NewsProcessor newsProcessor = mock(NewsProcessor.class);
    private final TelegramService telegramService = mock(TelegramService.class);
    private final TelegramMessageFormatter telegramMessageFormatter = mock(TelegramMessageFormatter.class);
    private final ArticleContentFetcher articleContentFetcher = mock(ArticleContentFetcher.class);
    private final ArticleTextExtractor articleTextExtractor = mock(ArticleTextExtractor.class);
    private final NewsRelevanceService newsRelevanceService = mock(NewsRelevanceService.class);
    private final NewsSummaryService newsSummaryService = mock(NewsSummaryService.class);
    private final NewsPublicationService newsPublicationService = mock(NewsPublicationService.class);
    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-09-15T12:00:00Z"),
            ZoneOffset.UTC
    );


    @Test
    void shouldFetchAndExtractContentForNewArticle() {
        NewsImportService service = createService();

        ReflectionTestUtils.setField(service, "servicePublicRssUrls", List.of("https://example.com/rss"));

        RssItem rssItem = mock(RssItem.class);

        NewsArticle article = new NewsArticle("Test article", "https://example.com/article", Instant.parse("2026-09-11T22:00:00Z"), NewsSource.SERVICE_PUBLIC);


        NewsSummary summary = new NewsSummary(
                "Русский заголовок",
                "Русское описание",
                "Практический вывод"
        );
        when(rssFeedReader.read("https://example.com/rss"))
                .thenReturn(List.of(rssItem));

        when(newsMapper.mapToNewsArticle(
                rssItem, NewsSource.SERVICE_PUBLIC))
                .thenReturn(article);

        when(newsDuplicateFilter.removeDuplicates(List.of(article)))
                .thenReturn(List.of(article));

        when(newsPersistenceService.saveNews(List.of(article)))
                .thenReturn(List.of(article));

        when(articleContentFetcher.fetch(article.link()))
                .thenReturn("<html><body>Article content</body></html>");

        when(articleTextExtractor.extract(
                "<html><body>Article content</body></html>"
        )).thenReturn("Article content");

        when(newsRelevanceService.evaluate("Article content")).thenReturn(new RelevanceResult(
                true,
                NewsCategory.OTHER,
                "Test reason"
        ));

        when(newsSummaryService.summarize("Article content")).thenReturn(summary);


        when(telegramMessageFormatter.format(article, summary, NewsCategory.OTHER))
                .thenReturn("Telegram message");

        service.importNews();

        verify(articleContentFetcher)
                .fetch("https://example.com/article");

        verify(articleTextExtractor)
                .extract("<html><body>Article content</body></html>");

        verify(newsRelevanceService).evaluate("Article content");

        verify(newsSummaryService).summarize("Article content");

        verify(newsPersistenceService).saveProcessedContent(article.link(), NewsCategory.OTHER, summary);

        verify(telegramMessageFormatter).format(article, summary, NewsCategory.OTHER);

        verify(newsPersistenceService)
                .saveProcessedContent(
                        eq(article.link()),
                        any(NewsCategory.class),
                        any(NewsSummary.class)
                );

        verifyNoInteractions(telegramService);
        verify(newsPersistenceService, never()).markAsPublished(article.link());
    }

    @Test
    void shouldNotPublishIrrelevantArticleToTelegram() {
        NewsImportService service = createService();

        ReflectionTestUtils.setField(service, "servicePublicRssUrls", List.of("https://example.rss"));

        RssItem rssItem = mock(RssItem.class);

        NewsArticle article = new NewsArticle("Test article", "https://example.rss", Instant.parse("2026-09-11T22:00:00Z"), NewsSource.SERVICE_PUBLIC);

        when(rssFeedReader.read("https://example.rss")).thenReturn(List.of(rssItem));

        when(newsMapper.mapToNewsArticle(
                rssItem, NewsSource.SERVICE_PUBLIC)).thenReturn(article);

        when(newsDuplicateFilter.removeDuplicates(List.of(article))).thenReturn(List.of(article));

        when(newsPersistenceService.saveNews(List.of(article))).thenReturn(List.of(article));

        when(articleContentFetcher.fetch(article.link())).thenReturn("<html><body>Article content</body></html>");

        when(articleTextExtractor.extract("<html><body>Article content</body></html>")).thenReturn("Article content");

        when(newsRelevanceService.evaluate("Article content")).thenReturn(new RelevanceResult(
                false,
                null,
                "Not relevant"));

        service.importNews();

        verify(newsRelevanceService).evaluate("Article content");

        verify(newsPersistenceService).markAsIrrelevant(article.link());

        verifyNoInteractions(telegramMessageFormatter);
        verifyNoInteractions(telegramService);
    }

    @Test
    void shouldContinueProcessingWhenArticleFails() {
        NewsImportService service = createService();
        ReflectionTestUtils.setField(
                service,
                "servicePublicRssUrls",
                List.of("https://example.com/rss")
        );

        RssItem firstRssItem = mock(RssItem.class);
        RssItem secondRssItem = mock(RssItem.class);

        NewsArticle firstArticle = new NewsArticle(
                "First article",
                "https://example.com/first",
                Instant.parse("2026-09-08T22:00:00Z")
                , NewsSource.SERVICE_PUBLIC);

        NewsArticle secondArticle = new NewsArticle(
                "Second article",
                "https://example.com/second",
                Instant.parse("2026-09-08T22:00:00Z")
                , NewsSource.SERVICE_PUBLIC);

        NewsSummary secondSummary = new NewsSummary(
                "Second Russian title",
                "Second Russian summary",
                "Second key point"
        );

        when(rssFeedReader.read("https://example.com/rss")).thenReturn(List.of(firstRssItem, secondRssItem));

        when(newsMapper.mapToNewsArticle(
                firstRssItem, NewsSource.SERVICE_PUBLIC))
                .thenReturn(firstArticle);

        when(newsMapper.mapToNewsArticle(
                secondRssItem, NewsSource.SERVICE_PUBLIC))
                .thenReturn(secondArticle);
        when(newsDuplicateFilter.removeDuplicates(List.of(firstArticle, secondArticle))).thenReturn(List.of(firstArticle, secondArticle));

        when(newsPersistenceService.saveNews(List.of(firstArticle, secondArticle))).thenReturn(List.of(firstArticle, secondArticle));

        when(articleContentFetcher.fetch(firstArticle.link())).thenThrow(new RuntimeException("Failed to fetch article"));

        when(articleContentFetcher.fetch(secondArticle.link())).thenReturn("<html><body>Second article content</body></html>");

        when(articleTextExtractor.extract("<html><body>Second article content</body></html>")).thenReturn("Second article content");

        when(newsRelevanceService.evaluate("Second article content")).thenReturn(new RelevanceResult(
                true,
                NewsCategory.OTHER,
                "Relevant"
        ));

        when(telegramMessageFormatter.format(secondArticle, secondSummary, NewsCategory.OTHER)).thenReturn("Second Telegram message");

        when(newsSummaryService.summarize("Second article content")).thenReturn(secondSummary);

        service.importNews();

        verify(newsRelevanceService).evaluate("Second article content");
        verify(newsPersistenceService, never()).markAsPublished(anyString());
    }

    @Test
    void shouldProcessPreviouslySavedNewArticle() {
        NewsImportService service = createService();

        ReflectionTestUtils.setField(
                service,
                "servicePublicRssUrls",
                List.of("https://example.com/rss")
        );

        NewsArticle pendingArticle = new NewsArticle(
                "Pending article",
                "https://example.com/pending",
                Instant.parse("2026-09-14T22:00:00Z")
                , NewsSource.SERVICE_PUBLIC);

        when(rssFeedReader.read("https://example.com/rss"))
                .thenReturn(List.of());

        when(newsDuplicateFilter.removeDuplicates(List.of()))
                .thenReturn(List.of());

        when(newsPersistenceService.findByStatus(NewsProcessingStatus.FAILED))
                .thenReturn(List.of());

        when(newsPersistenceService.findByStatus(NewsProcessingStatus.NEW))
                .thenReturn(List.of(pendingArticle));

        when(newsPersistenceService.saveNews(List.of()))
                .thenReturn(List.of());

        when(articleContentFetcher.fetch(pendingArticle.link()))
                .thenReturn("<html>content</html>");

        when(articleTextExtractor.extract("<html>content</html>"))
                .thenReturn("Article content");

        when(newsRelevanceService.evaluate("Article content"))
                .thenReturn(
                        new RelevanceResult(
                                false,
                                null,
                                "Not relevant"
                        )
                );

        service.importNews();

        verify(articleContentFetcher).fetch(pendingArticle.link());
        verify(newsRelevanceService).evaluate("Article content");

        verify(newsPersistenceService).updateStatus(
                pendingArticle.link(),
                NewsProcessingStatus.PROCESSED
        );
    }

    @Test
    void shouldRetryPreviouslyFailedArticle() {
        NewsImportService service = createService();

        ReflectionTestUtils.setField(
                service,
                "servicePublicRssUrls",
                List.of("https://example.com/rss")
        );

        NewsArticle failedArticle = new NewsArticle(
                "Failed article",
                "https://example.com/failed",
                Instant.parse("2026-09-14T22:00:00Z")
                , NewsSource.SERVICE_PUBLIC);

        when(rssFeedReader.read("https://example.com/rss"))
                .thenReturn(List.of());

        when(newsDuplicateFilter.removeDuplicates(List.of()))
                .thenReturn(List.of());

        when(newsPersistenceService.findByStatus(NewsProcessingStatus.FAILED))
                .thenReturn(List.of(failedArticle));

        when(newsPersistenceService.findByStatus(NewsProcessingStatus.NEW))
                .thenReturn(List.of());

        when(newsPersistenceService.saveNews(List.of()))
                .thenReturn(List.of());

        when(articleContentFetcher.fetch(failedArticle.link()))
                .thenReturn("<html>content</html>");

        when(articleTextExtractor.extract("<html>content</html>"))
                .thenReturn("Article content");

        when(newsRelevanceService.evaluate("Article content"))
                .thenReturn(
                        new RelevanceResult(
                                false,
                                null,
                                "Not relevant"
                        )
                );

        service.importNews();

        verify(articleContentFetcher)
                .fetch(failedArticle.link());

        verify(newsRelevanceService)
                .evaluate("Article content");

        verify(newsPersistenceService).updateStatus(
                failedArticle.link(),
                NewsProcessingStatus.PROCESSED
        );
    }

    @Test
    void shouldNotSendTelegramMessageWhenPublishingIsDisabled() {
        NewsImportService service = createService();

        ReflectionTestUtils.setField(service, "servicePublicRssUrls", List.of("https://example.com/rss"));

        RssItem rssItem = mock(RssItem.class);

        NewsArticle article = new NewsArticle("Test article", "https://example.com/article", Instant.parse("2026-09-11T22:00:00Z"), NewsSource.SERVICE_PUBLIC);


        NewsSummary summary = new NewsSummary(
                "Русский заголовок",
                "Русское описание",
                "Практический вывод"
        );
        when(rssFeedReader.read("https://example.com/rss"))
                .thenReturn(List.of(rssItem));

        when(newsMapper.mapToNewsArticle(
                rssItem, NewsSource.SERVICE_PUBLIC))
                .thenReturn(article);

        when(newsDuplicateFilter.removeDuplicates(List.of(article)))
                .thenReturn(List.of(article));

        when(newsPersistenceService.saveNews(List.of(article)))
                .thenReturn(List.of(article));

        when(articleContentFetcher.fetch(article.link()))
                .thenReturn("<html><body>Article content</body></html>");

        when(articleTextExtractor.extract(
                "<html><body>Article content</body></html>"
        )).thenReturn("Article content");

        when(newsRelevanceService.evaluate("Article content")).thenReturn(new RelevanceResult(
                true,
                NewsCategory.OTHER,
                "Test reason"
        ));

        when(newsSummaryService.summarize("Article content")).thenReturn(summary);


        when(telegramMessageFormatter.format(article, summary, NewsCategory.OTHER))
                .thenReturn("Telegram message");

        service.importNews();

        verify(articleContentFetcher)
                .fetch("https://example.com/article");

        verify(articleTextExtractor)
                .extract("<html><body>Article content</body></html>");

        verify(newsRelevanceService).evaluate("Article content");

        verify(newsSummaryService).summarize("Article content");

        verify(telegramMessageFormatter).format(article, summary, NewsCategory.OTHER);

        verifyNoInteractions(telegramService);

        verify(newsPersistenceService, never()).markAsPublished(article.link());

        //verify(telegramService).sendMessage("Telegram message");
    }


    @Test
    void shouldPublishProcessedArticleById() {
        NewsImportService service = createService();

        NewsArticle article = new NewsArticle(
                "Original French title",
                "https://example.com/article",
                Instant.parse("2026-09-22T22:00:00Z")
                , NewsSource.SERVICE_PUBLIC);

        NewsSummary summary = new NewsSummary(
                "Русский заголовок",
                "Русский текст новости",
                "Практический вывод"
        );

        ProcessedNewsArticle processedArticle = new ProcessedNewsArticle(
                article,
                summary,
                NewsCategory.HEALTHCARE
        );

        when(newsPersistenceService.findProcessedNotPublishedById(284L))
                .thenReturn(processedArticle);

        service.publishProcessedArticleById(284L);

        verify(newsPersistenceService).findProcessedNotPublishedById(284L);

        verify(newsPublicationService).publish(processedArticle);
    }

    @Test
    void shouldPropagatePublicationFailure() {
        NewsImportService service = createService();

        NewsArticle article = new NewsArticle(
                "Original French title",
                "https://example.com/article",
                Instant.parse("2026-09-22T22:00:00Z")
                , NewsSource.SERVICE_PUBLIC);

        NewsSummary summary = new NewsSummary(
                "Русский заголовок",
                "Русский текст новости",
                "Практический вывод"
        );

        ProcessedNewsArticle processedArticle = new ProcessedNewsArticle(
                article,
                summary,
                NewsCategory.HEALTHCARE
        );

        when(newsPersistenceService.findProcessedNotPublishedById(284L))
                .thenReturn(processedArticle);

        doThrow(new RuntimeException("Telegram unavailable")).when(newsPublicationService)
                .publish(processedArticle);

        assertThrows(RuntimeException.class, () -> service.publishProcessedArticleById(284L));

        verify(newsPersistenceService).findProcessedNotPublishedById(284L);

        verify(newsPublicationService).publish(processedArticle);
    }

    @Test
    void shouldSkipOutdatedRssArticleBeforeProcessing() {
        NewsImportService service = createService();

        ReflectionTestUtils.setField(
                service,
                "servicePublicRssUrls",
                List.of("https://example.com/rss")
        );

        RssItem rssItem = mock(RssItem.class);

        NewsArticle outdatedArticle = new NewsArticle(
                "Outdated article",
                "https://example.com/outdated",
                Instant.parse("2026-09-01T10:00:00Z"),
                NewsSource.SERVICE_PUBLIC
        );

        when(rssFeedReader.read("https://example.com/rss"))
                .thenReturn(List.of(rssItem));

        when(newsMapper.mapToNewsArticle(
                rssItem,
                NewsSource.SERVICE_PUBLIC
        )).thenReturn(outdatedArticle);

        when(newsDuplicateFilter.removeDuplicates(List.of()))
                .thenReturn(List.of());

        service.importNews();

        verify(newsDuplicateFilter).removeDuplicates(List.of());

        verify(newsPersistenceService).saveNews(List.of());

        verifyNoInteractions(
                articleContentFetcher,
                articleTextExtractor,
                newsRelevanceService,
                newsSummaryService,
                newsPublicationService
        );
    }

    @ParameterizedTest
    @EnumSource(
            value = NewsProcessingStatus.class,
            names = {"NEW", "FAILED"}
    )
    void shouldSkipOutdatedStoredArticle(NewsProcessingStatus status) {
        NewsImportService service = createService();

        ReflectionTestUtils.setField(
                service,
                "servicePublicRssUrls",
                List.of("https://example.com/rss")
        );

        NewsArticle outdatedArticle = new NewsArticle(
                "Outdated stored article",
                "https://example.com/outdated",
                Instant.parse("2026-09-01T10:00:00Z"),
                NewsSource.SERVICE_PUBLIC
        );

        when(rssFeedReader.read("https://example.com/rss"))
                .thenReturn(List.of());

        when(newsDuplicateFilter.removeDuplicates(List.of()))
                .thenReturn(List.of());

        when(newsPersistenceService.findByStatus(status))
                .thenReturn(List.of(outdatedArticle));

        service.importNews();

        verify(newsPersistenceService).findByStatus(status);

        verify(newsPersistenceService).saveNews(List.of());

        verifyNoInteractions(
                articleContentFetcher,
                articleTextExtractor,
                newsRelevanceService,
                newsSummaryService,
                newsPublicationService
        );
    }

    @Test
    void shouldSkipArticlePublishedBeforeSourceStartDate() {
        NewsImportService service = createService();

        ReflectionTestUtils.setField(
                service,
                "servicePublicRssUrls",
                List.of("https://example.com/rss")
        );

        ReflectionTestUtils.setField(
                service,
                "servicePublicStartDate",
                LocalDate.of(2026, 9, 15)
        );

        RssItem rssItem = mock(RssItem.class);

        NewsArticle article = new NewsArticle(
                "Article before source start date",
                "https://example.com/before-start",
                Instant.parse("2026-09-14T10:00:00Z"),
                NewsSource.SERVICE_PUBLIC
        );

        when(rssFeedReader.read("https://example.com/rss"))
                .thenReturn(List.of(rssItem));

        when(newsMapper.mapToNewsArticle(
                rssItem,
                NewsSource.SERVICE_PUBLIC
        )).thenReturn(article);

        when(newsDuplicateFilter.removeDuplicates(List.of()))
                .thenReturn(List.of());

        service.importNews();

        verify(newsDuplicateFilter).removeDuplicates(List.of());

        verify(newsPersistenceService).saveNews(List.of());

        verifyNoInteractions(
                articleContentFetcher,
                articleTextExtractor,
                newsRelevanceService,
                newsSummaryService,
                newsPublicationService
        );
    }

    private NewsImportService createService() {
        NewsImportService service = new NewsImportService(
                rssFeedReader,
                newsMapper,
                newsDuplicateFilter,
                newsPersistenceService,
                newsProcessor,
                telegramMessageFormatter,
                articleContentFetcher,
                articleTextExtractor,
                newsRelevanceService,
                newsSummaryService,
                newsPublicationService,
                FIXED_CLOCK
        );

        ReflectionTestUtils.setField(
                service,
                "servicePublicStartDate",
                LocalDate.of(2026, 9, 1)
        );

        return service;
    }

}
