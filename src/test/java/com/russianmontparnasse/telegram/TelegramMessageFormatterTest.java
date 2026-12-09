package com.russianmontparnasse.telegram;

import com.russianmontparnasse.news.NewsArticle;
import com.russianmontparnasse.news.NewsCategory;
import com.russianmontparnasse.news.NewsSource;
import com.russianmontparnasse.news.NewsSummary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class TelegramMessageFormatterTest {
    private final TelegramMessageFormatter formatter = new TelegramMessageFormatter();


    @Test
    void shouldFormatRussianNewsSummary() {
        NewsArticle article = new NewsArticle(
                "French title",
                "https://example.com/article",
                "2029-09-15"
        , NewsSource.SERVICE_PUBLIC);

        NewsSummary summary = new NewsSummary(
                "Крайний срок подачи декларации — 20 мая 2026 года",
                "Декларацию необходимо подать до 20 мая 2026 года.",
                "Проверьте срок для своего департамента."
        );

        String result = formatter.format(article, summary, NewsCategory.TAXES);

        assertEquals("""
                <b>Крайний срок подачи декларации — 20 мая 2026 года</b>
                
                <b>Главное:</b> Проверьте срок для своего департамента.
                
                <b>Подробности:</b>
                Декларацию необходимо подать до 20 мая 2026 года.
                
                #налоги
                
                Источник: https://example.com/article""", result);
    }

    @ParameterizedTest
    @CsvSource({
            "TAXES, #налоги",
            "SOCIAL_BENEFITS, #соцподдержка",
            "HEALTHCARE, #здоровье",
            "EMPLOYMENT, #работа",
            "HOUSING, #жилье",
            "FAMILY, #семья",
            "EDUCATION, #образование",
            "IMMIGRATION, #иммиграция",
            "ADMINISTRATION, #документы",
            "TRANSPORT, #транспорт",
            "FINANCE, #финансы",
            "CONSUMER_RIGHTS, #правапотребителей",
            "SECURITY, #безопасность",
            "OTHER, #другое"
    })
    void shouldAddHashTegForCategory(NewsCategory category, String expectedHashTag) {
        NewsArticle article = new NewsArticle(
                "French title",
                "https://example.com/article",
                "2026-09-16"
        , NewsSource.SERVICE_PUBLIC);

        NewsSummary summary = new NewsSummary(
                "Заголовок",
                "Описание",
                "Главное"
        );

        String result = formatter.format(article, summary, category);
        assertTrue(result.contains(expectedHashTag));
    }

    @Test
    void shouldEscapeHtmlGenerateContent() {
        NewsArticle article = new NewsArticle(
                "French title",
                "https://example.com/article?a=1&b=2",
                "2029-09-75"
        , NewsSource.SERVICE_PUBLIC);

        NewsSummary summary = new NewsSummary(
                "Доход < 10 000 € & новые правила",
                "Для дохода > 5 000 € действуют новые условия.",
                "Проверьте A & B."
        );

        String result = formatter.format(article, summary, NewsCategory.TAXES);

        assertTrue(result.contains("<b>Доход &lt; 10 000 € &amp; новые правила</b>"));
        assertTrue(result.contains("Для дохода &gt; 5 000 € действуют новые условия."));
        assertTrue(result.contains("Проверьте A &amp; B."));
        assertTrue(result.contains("https://example.com/article?a=1&amp;b=2"));
    }

    ;
}
