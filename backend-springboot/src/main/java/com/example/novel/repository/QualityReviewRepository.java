package com.example.novel.repository;

import com.example.novel.domain.QualityReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QualityReviewRepository extends JpaRepository<QualityReview, Long> {
    List<QualityReview> findByChapterIdOrderByCreatedAtDesc(Long chapterId);
    List<QualityReview> findByChapterIdIn(List<Long> chapterIds);
    Integer countByChapterIdIn(List<Long> chapterIds);
    void deleteByChapterIdIn(List<Long> chapterIds);
}
