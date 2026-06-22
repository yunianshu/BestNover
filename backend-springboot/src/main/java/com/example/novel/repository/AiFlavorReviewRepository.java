package com.example.novel.repository;

import com.example.novel.domain.AiFlavorReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiFlavorReviewRepository extends JpaRepository<AiFlavorReview, Long> {
    List<AiFlavorReview> findByChapterIdOrderByCreatedAtDesc(Long chapterId);
    List<AiFlavorReview> findByChapterIdIn(List<Long> chapterIds);
    Integer countByChapterIdIn(List<Long> chapterIds);
    void deleteByChapterIdIn(List<Long> chapterIds);
}
