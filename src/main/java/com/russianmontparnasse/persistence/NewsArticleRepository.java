package com.russianmontparnasse.persistence;

import com.russianmontparnasse.news.NewsProcessingStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;

import java.util.List;
import java.util.Optional;

public interface NewsArticleRepository extends JpaRepository<NewsArticleEntity, Long> {

    boolean existsByLink(String link);
    List<NewsArticleEntity> findByStatus(NewsProcessingStatus status);

    Optional<NewsArticleEntity> findByLink(String link);

    List<NewsArticleEntity> findByStatusAndRelevantTrueAndPublishedFalse(NewsProcessingStatus status);


    @Query("""
    SELECT n
    FROM NewsArticleEntity n
    WHERE n.status = :status
      AND n.relevant = true
      AND n.published = false
      AND n.publishedDate >= :minDate
    ORDER BY n.publishedDate DESC, n.id DESC
    """)
    List<NewsArticleEntity> findRecentUnpublished(
            @Param("status") NewsProcessingStatus status,
            @Param("minDate") Instant minDate,
            Pageable pageable
    );
}