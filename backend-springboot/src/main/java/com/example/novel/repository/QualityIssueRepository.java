package com.example.novel.repository;

import com.example.novel.domain.QualityIssue;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface QualityIssueRepository extends JpaRepository<QualityIssue, Long> {
    List<QualityIssue> findByReviewId(Long reviewId);
}
