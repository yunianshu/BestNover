package com.example.novel.repository;

import com.example.novel.domain.NovelOutlineReview;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OutlineReviewRepository extends JpaRepository<NovelOutlineReview, Long> {
    List<NovelOutlineReview> findByProjectIdAndChapterNoOrderByCreatedAtDesc(Long projectId, Integer chapterNo);
}
