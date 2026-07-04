package com.example.novel.service;

import com.example.novel.domain.ChapterVersion;
import com.example.novel.dto.ChapterVersionDto;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.ChapterVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChapterVersionService {

    private final ChapterVersionRepository chapterVersionRepository;
    private final com.example.novel.repository.ChapterRepository chapterRepository;

    @Transactional
    public ChapterVersionDto.Response create(ChapterVersionDto.CreateRequest req) {
        com.example.novel.domain.Chapter chapter = chapterRepository.findById(req.getChapterId())
                .orElseThrow(() -> new NotFoundException("Chapter not found: " + req.getChapterId()));
        Integer nextVersion = chapterVersionRepository.findFirstByChapterIdOrderByVersionNoDesc(req.getChapterId())
                .map(v -> v.getVersionNo() + 1)
                .orElse(1);
        ChapterVersion version = new ChapterVersion();
        version.setChapterId(req.getChapterId());
        version.setVersionNo(nextVersion);
        version.setVersionType(req.getVersionType() != null ? req.getVersionType() : com.example.novel.enums.ChapterVersionType.draft);
        version.setContent(req.getContent());
        version.setChangeSummary(req.getChangeSummary());
        version.setQualityScore(ScoreUtils.clampPercentScore(req.getQualityScore()));
        version.setStatus(com.example.novel.enums.ChapterVersionStatus.active);
        version.setCreatedBy(req.getCreatedBy());
        if (version.getVersionType() == com.example.novel.enums.ChapterVersionType.draft) {
            chapter.setContent(req.getContent());
            chapterRepository.save(chapter);
        }
        return toResponse(chapterVersionRepository.save(version));
    }

    @Transactional(readOnly = true)
    public List<ChapterVersionDto.Response> listByChapter(Long chapterId) {
        return chapterVersionRepository.findByChapterIdOrderByVersionNoDesc(chapterId).stream()
            .map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ChapterVersionDto.Response get(Long id) {
        return toResponse(findById(id));
    }

    public ChapterVersion findById(Long id) {
        return chapterVersionRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("ChapterVersion not found: " + id));
    }

    @Transactional
    public ChapterVersionDto.Response update(Long id, ChapterVersionDto.UpdateRequest req) {
        ChapterVersion version = findById(id);
        if (req.getContent() != null) {
            version.setContent(req.getContent());
            com.example.novel.domain.Chapter chapter = chapterRepository.findById(version.getChapterId()).orElse(null);
            if (chapter != null) {
                chapter.setContent(req.getContent());
                chapter.setWordCount(ChapterService.countWords(req.getContent()));
                chapterRepository.save(chapter);
            }
        }
        if (req.getVersionType() != null) version.setVersionType(req.getVersionType());
        if (req.getChangeSummary() != null) version.setChangeSummary(req.getChangeSummary());
        if (req.getQualityScore() != null) version.setQualityScore(ScoreUtils.clampPercentScore(req.getQualityScore()));
        if (req.getStatus() != null) version.setStatus(req.getStatus());
        return toResponse(chapterVersionRepository.save(version));
    }

    public ChapterVersionDto.Response toResponse(ChapterVersion version) {
        ChapterVersionDto.Response dto = new ChapterVersionDto.Response();
        dto.setId(version.getId());
        dto.setChapterId(version.getChapterId());
        dto.setVersionNo(version.getVersionNo());
        dto.setVersionType(version.getVersionType());
        dto.setContent(version.getContent());
        dto.setChangeSummary(version.getChangeSummary());
        dto.setQualityScore(ScoreUtils.clampPercentScore(version.getQualityScore()));
        dto.setStatus(version.getStatus());
        dto.setCreatedBy(version.getCreatedBy());
        dto.setCreatedAt(version.getCreatedAt());
        return dto;
    }
}
