package com.example.novel.repository;

import com.example.novel.domain.NovelOutline;
import com.example.novel.enums.OutlineStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OutlineRepository extends JpaRepository<NovelOutline, Long> {
    Optional<NovelOutline> findByProjectIdAndChapterNoAndVersionNo(Long projectId, Integer chapterNo, Integer versionNo);
    Optional<NovelOutline> findFirstByProjectIdAndChapterNoAndStatusOrderByIdDesc(
            Long projectId, Integer chapterNo, OutlineStatus status);
    List<NovelOutline> findByProjectIdAndChapterNoOrderByIdDesc(Long projectId, Integer chapterNo);
    List<NovelOutline> findByProjectIdAndStatusOrderByIdAsc(Long projectId, OutlineStatus status);
}
