package com.example.novel.service;

import com.example.novel.domain.PlotThread;
import com.example.novel.dto.PlotThreadDto;
import com.example.novel.enums.PlotThreadStatus;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.PlotThreadRepository;
import com.example.novel.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PlotThreadService {

    private final PlotThreadRepository plotThreadRepository;
    private final ProjectRepository projectRepository;

    @Transactional
    public PlotThreadDto.Response create(Long projectId, PlotThreadDto.CreateRequest req) {
        projectRepository.findById(projectId)
                .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));
        PlotThread pt = new PlotThread();
        pt.setProjectId(projectId);
        pt.setCode(req.getCode());
        pt.setTitle(req.getTitle());
        pt.setThreadType(req.getThreadType());
        pt.setDescription(req.getDescription());
        pt.setStartChapterNo(req.getStartChapterNo());
        pt.setExpectedEndChapterNo(req.getExpectedEndChapterNo());
        pt.setActualEndChapterNo(req.getActualEndChapterNo());
        pt.setCurrentStatus(req.getCurrentStatus() != null ? req.getCurrentStatus() : PlotThreadStatus.ongoing);
        pt.setRelatedCharacters(req.getRelatedCharacters());
        pt.setRelatedForeshadowings(req.getRelatedForeshadowings());
        pt.setNotes(req.getNotes());
        return toResponse(plotThreadRepository.save(pt));
    }

    @Transactional(readOnly = true)
    public List<PlotThreadDto.Response> listByProject(Long projectId) {
        return plotThreadRepository.findByProjectIdOrderByStartChapterNoAsc(projectId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public PlotThreadDto.Response get(Long id) {
        PlotThread pt = findById(id);
        return toResponse(pt);
    }

    @Transactional
    public PlotThreadDto.Response update(Long id, PlotThreadDto.UpdateRequest req) {
        PlotThread pt = findById(id);
        if (req.getCode() != null) pt.setCode(req.getCode());
        if (req.getTitle() != null) pt.setTitle(req.getTitle());
        if (req.getThreadType() != null) pt.setThreadType(req.getThreadType());
        if (req.getDescription() != null) pt.setDescription(req.getDescription());
        if (req.getStartChapterNo() != null) pt.setStartChapterNo(req.getStartChapterNo());
        if (req.getExpectedEndChapterNo() != null) pt.setExpectedEndChapterNo(req.getExpectedEndChapterNo());
        if (req.getActualEndChapterNo() != null) pt.setActualEndChapterNo(req.getActualEndChapterNo());
        if (req.getCurrentStatus() != null) pt.setCurrentStatus(req.getCurrentStatus());
        if (req.getRelatedCharacters() != null) pt.setRelatedCharacters(req.getRelatedCharacters());
        if (req.getRelatedForeshadowings() != null) pt.setRelatedForeshadowings(req.getRelatedForeshadowings());
        if (req.getNotes() != null) pt.setNotes(req.getNotes());
        return toResponse(plotThreadRepository.save(pt));
    }

    @Transactional
    public void delete(Long id) {
        plotThreadRepository.delete(findById(id));
    }

    public PlotThread findById(Long id) {
        return plotThreadRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("PlotThread not found: " + id));
    }

    public PlotThreadDto.Response toResponse(PlotThread pt) {
        PlotThreadDto.Response dto = new PlotThreadDto.Response();
        dto.setId(pt.getId());
        dto.setProjectId(pt.getProjectId());
        dto.setCode(pt.getCode());
        dto.setTitle(pt.getTitle());
        dto.setThreadType(pt.getThreadType());
        dto.setDescription(pt.getDescription());
        dto.setStartChapterNo(pt.getStartChapterNo());
        dto.setExpectedEndChapterNo(pt.getExpectedEndChapterNo());
        dto.setActualEndChapterNo(pt.getActualEndChapterNo());
        dto.setCurrentStatus(pt.getCurrentStatus());
        dto.setRelatedCharacters(pt.getRelatedCharacters());
        dto.setRelatedForeshadowings(pt.getRelatedForeshadowings());
        dto.setNotes(pt.getNotes());
        dto.setCreatedAt(pt.getCreatedAt());
        dto.setUpdatedAt(pt.getUpdatedAt());
        return dto;
    }
}
