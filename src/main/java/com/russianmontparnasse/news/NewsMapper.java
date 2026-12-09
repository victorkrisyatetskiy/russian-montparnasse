package com.russianmontparnasse.news;

import com.russianmontparnasse.persistence.NewsArticleEntity;
import com.russianmontparnasse.rss.RssItem;
import org.springframework.stereotype.Component;

@Component
public class NewsMapper {

    // Existing method
    public NewsArticle mapToNewsArticle(RssItem rssItem, NewsSource source) {
        if (rssItem == null) {
            throw new IllegalArgumentException("RssItem cannot be null");
        }
        if (source == null){
            throw new IllegalArgumentException("NewsSource cannot be null");
        }

        return new NewsArticle(
                rssItem.title(),
                rssItem.link(),
                rssItem.publishedDate(),
                source
        );
    }

    // New method for mapping NewsArticleEntity to NewsArticle
    public NewsArticle mapToNewsArticle(NewsArticleEntity entity) {
        if (entity == null) {
            throw new IllegalArgumentException("NewsArticleEntity cannot be null");
        }

        return new NewsArticle(
                entity.getTitle(),
                entity.getLink(),
                entity.getPublishedDate(),
                entity.getSource()
        );
    }
}