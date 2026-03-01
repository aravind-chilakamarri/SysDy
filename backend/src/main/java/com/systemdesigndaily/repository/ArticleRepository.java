package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ArticleRepository extends JpaRepository<Article, UUID> {

    List<Article> findByStatus(ArticleStatus status);

    Optional<Article> findByCanonicalUrl(String canonicalUrl);

    @Query("SELECT a FROM Article a LEFT JOIN FETCH a.source WHERE a.id = :id")
    Optional<Article> findByIdWithSource(@Param("id") UUID id);

    List<Article> findByIdIn(List<UUID> ids);

    @Query("SELECT a FROM Article a WHERE a.status = :status ORDER BY a.publishedAt DESC")
    Page<Article> findByStatusPaged(@Param("status") ArticleStatus status, Pageable pageable);

    @Query("""
            SELECT a FROM Article a
            WHERE a.id NOT IN (
                SELECT ur.articleId FROM UserRead ur WHERE ur.userId = :userId
            )
            AND a.status = 'PROCESSED'
            ORDER BY a.publishedAt DESC
            """)
    List<Article> findUnreadProcessedArticles(@Param("userId") UUID userId);

    /** Unread articles (any status) - includes NEW from ingestion before processing. */
    @Query("""
            SELECT DISTINCT a FROM Article a
            LEFT JOIN FETCH a.source
            WHERE a.id NOT IN (
                SELECT ur.articleId FROM UserRead ur WHERE ur.userId = :userId
            )
            ORDER BY a.publishedAt DESC
            """)
    List<Article> findUnreadArticlesAnyStatus(@Param("userId") UUID userId);

    @Query("""
            SELECT a FROM Article a
            LEFT JOIN Source s ON a.source = s
            WHERE a.id NOT IN (
                SELECT ur.articleId FROM UserRead ur WHERE ur.userId = :userId
            )
            AND a.status = 'PROCESSED'
            ORDER BY s.weight DESC, a.publishedAt DESC
            """)
    List<Article> findUnreadArticlesRanked(@Param("userId") UUID userId);

    @Query("SELECT a FROM Article a WHERE LOWER(a.title) LIKE LOWER(CONCAT('%', :query, '%'))")
    Page<Article> searchByTitle(@Param("query") String query, Pageable pageable);

    @Query("""
            SELECT a FROM Article a
            WHERE a.id NOT IN (SELECT ur.articleId FROM UserRead ur WHERE ur.userId = :userId)
            ORDER BY a.publishedAt DESC
            """)
    Page<Article> findUnreadByUser(@Param("userId") UUID userId, Pageable pageable);

    @Query("""
            SELECT a FROM Article a
            WHERE a.id NOT IN (SELECT ur.articleId FROM UserRead ur WHERE ur.userId = :userId)
            AND LOWER(a.title) LIKE LOWER(CONCAT('%', :query, '%'))
            ORDER BY a.publishedAt DESC
            """)
    Page<Article> findUnreadByUserWithQuery(@Param("userId") UUID userId, @Param("query") String query, Pageable pageable);

    @Query("""
            SELECT a FROM Article a
            WHERE a.id IN (SELECT ur.articleId FROM UserRead ur WHERE ur.userId = :userId)
            ORDER BY a.publishedAt DESC
            """)
    Page<Article> findReadByUser(@Param("userId") UUID userId, Pageable pageable);

    @Query("""
            SELECT a FROM Article a
            WHERE a.id IN (SELECT ur.articleId FROM UserRead ur WHERE ur.userId = :userId)
            AND LOWER(a.title) LIKE LOWER(CONCAT('%', :query, '%'))
            ORDER BY a.publishedAt DESC
            """)
    Page<Article> findReadByUserWithQuery(@Param("userId") UUID userId, @Param("query") String query, Pageable pageable);
}
