package com.example.novel.repository;

import com.example.novel.domain.ChapterVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ChapterVersionRepository extends JpaRepository<ChapterVersion, Long> {
    List<ChapterVersion> findByChapterIdOrderByVersionNoDesc(Long chapterId);

    Optional<ChapterVersion> findTopByChapterIdOrderByVersionNoDesc(Long chapterId);

    Optional<ChapterVersion> findFirstByChapterIdOrderByVersionNoDesc(Long chapterId);

    Integer countByChapterId(Long chapterId);
    Integer countByChapterIdIn(List<Long> chapterIds);
    void deleteByChapterId(Long chapterId);
    void deleteByChapterIdIn(List<Long> chapterIds);
}
