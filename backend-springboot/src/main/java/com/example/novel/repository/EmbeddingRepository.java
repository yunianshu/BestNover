package com.example.novel.repository;

import com.example.novel.domain.Embedding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EmbeddingRepository extends JpaRepository<Embedding, Long> {
    List<Embedding> findByProjectIdAndTargetType(Long projectId, String targetType);

    @Query(value = "SELECT e.* FROM novel_embedding e WHERE e.project_id = :projectId ORDER BY e.embedding <-> :vector LIMIT :limit", nativeQuery = true)
    List<Embedding> searchByVector(@Param("projectId") Long projectId, @Param("vector") float[] vector, @Param("limit") int limit);
    void deleteByProjectId(Long projectId);
}
