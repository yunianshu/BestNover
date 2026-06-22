package com.example.novel.repository;

import com.example.novel.domain.Chapter;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChapterRepository extends JpaRepository<Chapter, Long> {
    List<Chapter> findByProjectIdOrderByChapterNoAsc(Long projectId);
    List<Chapter> findByProjectIdAndChapterNoLessThanOrderByChapterNoDesc(Long projectId, Integer chapterNo);
    Optional<Chapter> findByProjectIdAndChapterNo(Long projectId, Integer chapterNo);
    void deleteByProjectId(Long projectId);
}
