package com.systemdesigndaily.repository;

import com.systemdesigndaily.entity.ArticleChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ArticleChunkRepository extends JpaRepository<ArticleChunk, UUID> {

    List<ArticleChunk> findByArticleIdOrderByChunkIndex(UUID articleId);

    @Query(value = "SELECT * FROM article_chunks WHERE article_id = :articleId ORDER BY embedding <=> cast(:embedding as vector) LIMIT :limit",
            nativeQuery = true)
    List<ArticleChunk> findSimilarChunks(@Param("articleId") UUID articleId,
                                          @Param("embedding") String embedding,
                                          @Param("limit") int limit);

    @Query(value = "SELECT * FROM article_chunks ORDER BY embedding <=> cast(:embedding as vector) LIMIT :limit",
            nativeQuery = true)
    List<ArticleChunk> findGloballySimilarChunks(@Param("embedding") String embedding,
                                                  @Param("limit") int limit);

    @Modifying
    @Query(value = "UPDATE article_chunks SET embedding = cast(:embedding as vector) WHERE id = :id",
            nativeQuery = true)
    void updateEmbedding(@Param("id") UUID id, @Param("embedding") String embedding);

    void deleteByArticleId(UUID articleId);
}
