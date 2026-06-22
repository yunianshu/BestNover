package com.example.novel.service;

import com.example.novel.domain.Chapter;
import com.example.novel.domain.ChapterCommit;
import com.example.novel.domain.ChapterVersion;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.ChapterRepository;
import com.example.novel.repository.ChapterVersionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommitExtractorService {

    private final ChapterCommitService chapterCommitService;
    private final ChapterRepository chapterRepository;
    private final ChapterVersionRepository chapterVersionRepository;

    public ChapterCommit extractCommit(Long chapterId) {
        Long versionId = chapterVersionRepository.findFirstByChapterIdOrderByVersionNoDesc(chapterId)
            .map(ChapterVersion::getId)
            .orElseThrow(() -> new NotFoundException("No version found for chapter: " + chapterId));
        return extractCommit(chapterId, versionId);
    }

    public ChapterCommit extractCommit(Long chapterId, Long versionId) {
        Chapter chapter = chapterRepository.findById(chapterId)
            .orElseThrow(() -> new NotFoundException("Chapter not found: " + chapterId));
        log.info("Extracting commit for chapter {} version {}", chapterId, versionId);
        return chapterCommitService.extractCommit(chapter.getProjectId(), chapterId, versionId);
    }
}
