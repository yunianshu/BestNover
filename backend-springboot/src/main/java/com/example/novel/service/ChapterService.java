package com.example.novel.service;

import com.example.novel.domain.Chapter;
import com.example.novel.domain.ChapterVersion;
import com.example.novel.dto.ChapterDto;
import com.example.novel.enums.ChapterStatus;
import com.example.novel.enums.ChapterVersionType;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.ChapterRepository;
import com.example.novel.repository.ChapterVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChapterService {

    private final ChapterRepository chapterRepository;
    private final ChapterVersionRepository chapterVersionRepository;

    @Transactional
    public ChapterDto.Response create(Long projectId, ChapterDto.CreateRequest request) {
        if (request.getChapterNo() == null) {
            throw new IllegalArgumentException("chapterNo is required");
        }
        if (chapterRepository.findByProjectIdAndChapterNo(projectId, request.getChapterNo()).isPresent()) {
            throw new IllegalArgumentException("Chapter number already exists: " + request.getChapterNo());
        }
        Chapter chapter = new Chapter();
        chapter.setProjectId(projectId);
        chapter.setVolumeNo(request.getVolumeNo());
        chapter.setChapterNo(request.getChapterNo());
        chapter.setTitle(request.getTitle());
        chapter.setContent(request.getContent() != null ? request.getContent() : "");
        chapter.setWordCount(countWords(chapter.getContent()));
        chapter.setSummary(request.getSummary());
        chapter.setStatus(request.getStatus() != null ? request.getStatus() : ChapterStatus.draft);
        chapter = chapterRepository.save(chapter);

        if (request.getContent() != null && !request.getContent().isEmpty()) {
            saveVersion(chapter, request.getContent(), "初始创建");
        }

        return toResponse(chapter);
    }

    @Transactional(readOnly = true)
    public List<ChapterDto.Response> listByProject(Long projectId) {
        return chapterRepository.findByProjectIdOrderByChapterNoAsc(projectId).stream()
            .map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ChapterDto.Response get(Long id) {
        return toResponse(findById(id));
    }

    @Transactional
    public ChapterDto.Response update(Long id, ChapterDto.UpdateRequest request) {
        Chapter chapter = findById(id);
        if (request.getVolumeNo() != null) chapter.setVolumeNo(request.getVolumeNo());
        if (request.getChapterNo() != null) chapter.setChapterNo(request.getChapterNo());
        if (request.getTitle() != null) chapter.setTitle(request.getTitle());
        if (request.getContent() != null) {
            chapter.setContent(request.getContent());
            chapter.setWordCount(countWords(request.getContent()));
        }
        if (request.getSummary() != null) chapter.setSummary(request.getSummary());
        if (request.getStatus() != null) chapter.setStatus(request.getStatus());
        return toResponse(chapterRepository.save(chapter));
    }

    @Transactional
    public void delete(Long id) {
        Chapter chapter = findById(id);
        chapterVersionRepository.deleteByChapterId(chapter.getId());
        chapterRepository.delete(chapter);
    }

    public Chapter findById(Long id) {
        return chapterRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Chapter not found: " + id));
    }

    @Transactional
    public ChapterVersion saveVersion(Chapter chapter, String content, String changeSummary) {
        int nextVersion = chapterVersionRepository.countByChapterId(chapter.getId()) + 1;
        ChapterVersion version = new ChapterVersion();
        version.setChapterId(chapter.getId());
        version.setVersionNo(nextVersion);
        version.setVersionType(ChapterVersionType.draft);
        version.setContent(content != null ? content : "");
        version.setChangeSummary(changeSummary);
        version.setStatus(com.example.novel.enums.ChapterVersionStatus.active);
        version.setCreatedBy("system");
        return chapterVersionRepository.save(version);
    }

    @Transactional
    public ChapterVersion saveVersion(Long chapterId, String content, String changeSummary, String versionTypeName) {
        Chapter chapter = findById(chapterId);
        int nextVersion = chapterVersionRepository.countByChapterId(chapterId) + 1;
        ChapterVersion version = new ChapterVersion();
        version.setChapterId(chapterId);
        version.setVersionNo(nextVersion);
        version.setVersionType(parseVersionType(versionTypeName));
        version.setContent(content != null ? content : "");
        version.setChangeSummary(changeSummary);
        version.setStatus(com.example.novel.enums.ChapterVersionStatus.active);
        version.setCreatedBy("system");
        chapter.setContent(content != null ? content : "");
        chapter.setWordCount(countWords(content));
        chapterRepository.save(chapter);
        return chapterVersionRepository.save(version);
    }

    private ChapterVersionType parseVersionType(String name) {
        if (name == null) return ChapterVersionType.draft;
        try {
            return ChapterVersionType.valueOf(name);
        } catch (IllegalArgumentException e) {
            return ChapterVersionType.draft;
        }
    }

    public ChapterDto.Response toResponse(Chapter chapter) {
        ChapterDto.Response dto = new ChapterDto.Response();
        dto.setId(chapter.getId());
        dto.setProjectId(chapter.getProjectId());
        dto.setVolumeNo(chapter.getVolumeNo());
        dto.setChapterNo(chapter.getChapterNo());
        dto.setTitle(chapter.getTitle());
        dto.setContent(chapter.getContent());
        dto.setWordCount(chapter.getWordCount());
        dto.setSummary(chapter.getSummary());
        dto.setStatus(chapter.getStatus());
        dto.setCreatedAt(chapter.getCreatedAt());
        dto.setUpdatedAt(chapter.getUpdatedAt());
        return dto;
    }

    public static int countWords(String text) {
        if (text == null || text.isBlank()) return 0;
        return text.replaceAll("\\s+", "").length();
    }
}
