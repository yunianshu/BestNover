package com.example.novel.repository;

import com.example.novel.domain.AiFlavorIssue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiFlavorIssueRepository extends JpaRepository<AiFlavorIssue, Long> {
    List<AiFlavorIssue> findByReviewId(Long reviewId);
    Integer countByReviewIdIn(List<Long> reviewIds);
    void deleteByReviewIdIn(List<Long> reviewIds);
}
