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
    private final org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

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
        // 原生 SQL 按外键依赖顺序清理全部子表(2026-06-26 修复"无法删除项目":
        // 旧实现漏清 outline/outline_review/candidate/commit/review/pipeline_run/issue 等,
        // 对有生成数据的项目会触发 FK 约束失败)。子查询保证顺序正确,无需逐表加 repo 方法。
        jdbcTemplate.update("DELETE FROM novel_quality_issue WHERE review_id IN (SELECT id FROM novel_quality_review WHERE project_id = ?)", projectId);
        jdbcTemplate.update("DELETE FROM novel_ai_flavor_issue WHERE review_id IN (SELECT id FROM novel_ai_flavor_review WHERE project_id = ?)", projectId);
        jdbcTemplate.update("DELETE FROM novel_chapter_commit WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_quality_review WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_ai_flavor_review WHERE project_id = ?", projectId);
        // chapter_version 必须在 quality_review/ai_flavor_review 之后删(它们有 version_id 外键指向它)
        jdbcTemplate.update("DELETE FROM novel_chapter_version WHERE chapter_id IN (SELECT id FROM novel_chapter WHERE project_id = ?)", projectId);
        jdbcTemplate.update("DELETE FROM novel_chapter WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_outline_review WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_outline WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_generation_candidate WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_ai_job WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_pipeline_stage_run WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_pipeline_run WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_context_pack_item WHERE context_pack_id IN (SELECT id FROM novel_context_pack WHERE project_id = ?)", projectId);
        jdbcTemplate.update("DELETE FROM novel_context_pack WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_character_state WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_character WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_task WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_foreshadowing WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_plot_thread WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_bible WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_embedding WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_author_style_profile WHERE project_id = ?", projectId);
        jdbcTemplate.update("DELETE FROM novel_forbidden_phrase WHERE project_id = ?", projectId);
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
