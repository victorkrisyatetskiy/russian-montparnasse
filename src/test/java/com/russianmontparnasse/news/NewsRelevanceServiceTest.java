package com.russianmontparnasse.news;

import com.russianmontparnasse.openai.OpenAiClient;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.io.Resource;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class NewsRelevanceServiceTest {
    private final Resource relevancePrompt = mock(Resource.class);
    private final OpenAiClient openAiClient = mock(OpenAiClient.class);
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final NewsRelevanceService relevanceService = new NewsRelevanceService(relevancePrompt, openAiClient, objectMapper);

    @Disabled
    @Test
    void shouldConsiderArticleRelevant(){
        String articleText = "Some article content";

        RelevanceResult result = relevanceService.evaluate(articleText);

        assertTrue(result.relevant());
    }

    @Test
    void shouldCallOpenAi() throws IOException {
        when(relevancePrompt.getContentAsString(StandardCharsets.UTF_8)).thenReturn("Classification prompt");

        when(openAiClient.sendStructured(eq("Classification prompt\n\nARTICLE:\nArticle text"), anyMap())).thenReturn("""
                {"relevant": true,
                "category": "ECONOMY",
                "reason": "Tax rules changed."
                }
                """);

        RelevanceResult result = relevanceService.evaluate("Article text");

        assertTrue(result.relevant());
        assertEquals(NewsCategory.ECONOMY, result.category());
        assertEquals("Tax rules changed.", result.reason());

        //assertEquals("OpenAI response", result.reason());

        verify(openAiClient).sendStructured(eq("Classification prompt\n\nARTICLE:\nArticle text"), anyMap());
    }

    @Test
    void shouldConsiderArticleIrrelevant() throws IOException{
        when(relevancePrompt.getContentAsString(StandardCharsets.UTF_8)).thenReturn("Classification prompt");

        when(openAiClient.sendStructured(eq("Classification prompt\n\nARTICLE:\nArticle text"),
                anyMap())).thenReturn("""
                {"relevant": false,
                "category": null,
                "reason": "The article has not particular impact"
                }
                """);

        RelevanceResult result = relevanceService.evaluate("Article text");

        assertFalse(result.relevant());
        assertNull(result.category());
        assertEquals("The article has not particular impact", result.reason());
    }

    @Test
    void shouldBuildSchemaFromNewsCategoryEnum() throws IOException {
        when(relevancePrompt.getContentAsString(StandardCharsets.UTF_8))
                .thenReturn("Classification prompt");

        when(openAiClient.sendStructured(anyString(), anyMap()))
                .thenReturn("""
                    {
                        "relevant": true,
                        "category": "ECONOMY",
                        "reason": "Tax rules changed."
                    }
                    """);

        relevanceService.evaluate("Article text");

        ArgumentCaptor<Map<String, Object>> schemaCaptor =
                ArgumentCaptor.captor();

        verify(openAiClient).sendStructured(
                anyString(),
                schemaCaptor.capture()
        );

        Map<String, Object> schema = schemaCaptor.getValue();

        Map<?, ?> properties = (Map<?, ?>) schema.get("properties");
        Map<?, ?> category = (Map<?, ?>) properties.get("category");
        List<?> anyOf = (List<?>) category.get("anyOf");

        Map<?, ?> enumSchema = (Map<?, ?>) anyOf.get(0);
        Map<?, ?> nullSchema = (Map<?, ?>) anyOf.get(1);

        List<String> expectedCategories = Arrays.stream(NewsCategory.values())
                .map(Enum::name)
                .toList();

        assertEquals("string", enumSchema.get("type"));
        assertEquals(expectedCategories, enumSchema.get("enum"));
        assertEquals("null", nullSchema.get("type"));
    }
}
