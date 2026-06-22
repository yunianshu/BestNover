package com.example.novel.repository;

import com.example.novel.domain.ChapterCommit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChapterCommitRepository extends JpaRepository<ChapterCommit, Long> {
    List<ChapterCommit> findByChapterIdOrderByCreatedAtDesc(Long chapterId);
    Optional<ChapterCommit> findByVersionId(Long versionId);
    Integer countByChapterIdIn(List<Long> chapterIds);
    void deleteByChapterIdIn(List<Long> chapterIds);
}
