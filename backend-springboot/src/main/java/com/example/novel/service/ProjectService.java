package com.example.novel.service;

import com.example.novel.domain.Project;
import com.example.novel.dto.ProjectDto;
import com.example.novel.enums.ProjectStatus;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final ChapterRepository chapterRepository;
    private final ChapterVersionRepository chapterVersionRepository;
    private final CharacterRepository characterRepository;
    private final CharacterStateRepository characterStateRepository;
    private final TaskRepository taskRepository;
    private final ForeshadowingRepository foreshadowingRepository;
    private final PlotThreadRepository plotThreadRepository;
    private final BibleRepository bibleRepository;
    private final ContextPackRepository contextPackRepository;
    private final ContextPackItemRepository contextPackItemRepository;
    private final EmbeddingRepository embeddingRepository;
    private final AuthorStyleProfileRepository authorStyleProfileRepository;
    private final ForbiddenPhraseRepository forbiddenPhraseRepository;

    @Transactional
    public ProjectDto.Response create(ProjectDto.CreateRequest request) {
        Project project = new Project();
        project.setName(request.getName());
        project.setGenre(request.getGenre());
        project.setStyle(request.getStyle());
        project.setTargetWords(request.getTargetWords());
        project.setCurrentWords(0L);
        project.setStatus(ProjectStatus.active);
        return toResponse(projectRepository.save(project));
    }

    @Transactional(readOnly = true)
    public List<ProjectDto.Response> list() {
        return projectRepository.findAll().stream().map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ProjectDto.Response get(Long id) {
        return toResponse(findById(id));
    }

    @Transactional
    public ProjectDto.Response update(Long id, ProjectDto.UpdateRequest request) {
        Project project = findById(id);
        if (request.getName() != null) project.setName(request.getName());
        if (request.getGenre() != null) project.setGenre(request.getGenre());
        if (request.getStyle() != null) project.setStyle(request.getStyle());
        if (request.getTargetWords() != null) project.setTargetWords(request.getTargetWords());
        if (request.getCurrentWords() != null) project.setCurrentWords(request.getCurrentWords());
        if (request.getStatus() != null) project.setStatus(request.getStatus());
        return toResponse(projectRepository.save(project));
    }

    @Transactional
    public void delete(Long id) {
        Project project = findById(id);
        Long projectId = project.getId();

        List<Long> chapterIds = chapterRepository.findByProjectIdOrderByChapterNoAsc(projectId).stream()
                .map(com.example.novel.domain.Chapter::getId)
                .collect(Collectors.toList());
        if (!chapterIds.isEmpty()) {
            chapterVersionRepository.deleteByChapterIdIn(chapterIds);
            chapterRepository.deleteByProjectId(projectId);
        }

        characterStateRepository.deleteByProjectId(projectId);
        characterRepository.deleteByProjectId(projectId);

        taskRepository.deleteByProjectId(projectId);
        foreshadowingRepository.deleteByProjectId(projectId);
        plotThreadRepository.deleteByProjectId(projectId);
        bibleRepository.deleteByProjectId(projectId);

        List<Long> contextPackIds = contextPackRepository.findByProjectIdOrderByCreatedAtDesc(projectId).stream()
                .map(com.example.novel.domain.ContextPack::getId)
                .collect(Collectors.toList());
        if (!contextPackIds.isEmpty()) {
            contextPackItemRepository.deleteByContextPackIdIn(contextPackIds);
            contextPackRepository.deleteByProjectId(projectId);
        }

        embeddingRepository.deleteByProjectId(projectId);
        authorStyleProfileRepository.deleteByProjectId(projectId);
        forbiddenPhraseRepository.deleteByProjectId(projectId);

        projectRepository.delete(project);
    }

    public Project findById(Long id) {
        return projectRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Project not found: " + id));
    }

    public ProjectDto.Response toResponse(Project project) {
        ProjectDto.Response dto = new ProjectDto.Response();
        dto.setId(project.getId());
        dto.setName(project.getName());
        dto.setGenre(project.getGenre());
        dto.setStyle(project.getStyle());
        dto.setTargetWords(project.getTargetWords());
        dto.setCurrentWords(project.getCurrentWords());
        dto.setStatus(project.getStatus());
        dto.setCreatedAt(project.getCreatedAt());
        dto.setUpdatedAt(project.getUpdatedAt());
        return dto;
    }
}
