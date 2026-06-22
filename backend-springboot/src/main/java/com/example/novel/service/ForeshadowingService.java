package com.example.novel.service;

import com.example.novel.domain.Foreshadowing;
import com.example.novel.dto.ForeshadowingDto;
import com.example.novel.enums.ForeshadowingStatus;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.ForeshadowingRepository;
import com.example.novel.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ForeshadowingService {

    private final ForeshadowingRepository foreshadowingRepository;
    private final ProjectRepository projectRepository;

    @Transactional
    public ForeshadowingDto.Response create(Long projectId, ForeshadowingDto.CreateRequest request) {
        projectRepository.findById(projectId)
            .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));
        Foreshadowing f = new Foreshadowing();
        f.setProjectId(projectId);
        f.setCode(request.getCode());
        f.setTitle(request.getTitle());
        f.setType(request.getType());
        f.setPlantedChapterNo(request.getPlantedChapterNo());
        f.setCurrentStatus(request.getCurrentStatus() != null ? request.getCurrentStatus() : ForeshadowingStatus.未埋设);
        f.setExpectedPayoffChapterNo(request.getExpectedPayoffChapterNo());
        f.setPayoffMethod(request.getPayoffMethod());
        f.setRelatedCharacters(request.getRelatedCharacters());
        f.setRelatedItems(request.getRelatedItems());
        f.setRiskLevel(request.getRiskLevel());
        f.setNotes(request.getNotes());
        return toResponse(foreshadowingRepository.save(f));
    }

    @Transactional(readOnly = true)
    public List<ForeshadowingDto.Response> listByProject(Long projectId) {
        return foreshadowingRepository.findByProjectId(projectId).stream()
            .map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public ForeshadowingDto.Response get(Long id) {
        return toResponse(findById(id));
    }

    @Transactional
    public ForeshadowingDto.Response update(Long id, ForeshadowingDto.UpdateRequest request) {
        Foreshadowing f = findById(id);
        if (request.getCode() != null) f.setCode(request.getCode());
        if (request.getTitle() != null) f.setTitle(request.getTitle());
        if (request.getType() != null) f.setType(request.getType());
        if (request.getPlantedChapterNo() != null) f.setPlantedChapterNo(request.getPlantedChapterNo());
        if (request.getCurrentStatus() != null) f.setCurrentStatus(request.getCurrentStatus());
        if (request.getExpectedPayoffChapterNo() != null) f.setExpectedPayoffChapterNo(request.getExpectedPayoffChapterNo());
        if (request.getActualPayoffChapterNo() != null) f.setActualPayoffChapterNo(request.getActualPayoffChapterNo());
        if (request.getPayoffMethod() != null) f.setPayoffMethod(request.getPayoffMethod());
        if (request.getRelatedCharacters() != null) f.setRelatedCharacters(request.getRelatedCharacters());
        if (request.getRelatedItems() != null) f.setRelatedItems(request.getRelatedItems());
        if (request.getRiskLevel() != null) f.setRiskLevel(request.getRiskLevel());
        if (request.getNotes() != null) f.setNotes(request.getNotes());
        return toResponse(foreshadowingRepository.save(f));
    }

    @Transactional
    public void delete(Long id) {
        foreshadowingRepository.delete(findById(id));
    }

    public Foreshadowing findById(Long id) {
        return foreshadowingRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Foreshadowing not found: " + id));
    }

    public ForeshadowingDto.Response toResponse(Foreshadowing f) {
        ForeshadowingDto.Response dto = new ForeshadowingDto.Response();
        dto.setId(f.getId());
        dto.setProjectId(f.getProjectId());
        dto.setCode(f.getCode());
        dto.setTitle(f.getTitle());
        dto.setType(f.getType());
        dto.setPlantedChapterNo(f.getPlantedChapterNo());
        dto.setCurrentStatus(f.getCurrentStatus());
        dto.setExpectedPayoffChapterNo(f.getExpectedPayoffChapterNo());
        dto.setActualPayoffChapterNo(f.getActualPayoffChapterNo());
        dto.setPayoffMethod(f.getPayoffMethod());
        dto.setRelatedCharacters(f.getRelatedCharacters());
        dto.setRelatedItems(f.getRelatedItems());
        dto.setRiskLevel(f.getRiskLevel());
        dto.setNotes(f.getNotes());
        dto.setCreatedAt(f.getCreatedAt());
        dto.setUpdatedAt(f.getUpdatedAt());
        return dto;
    }
}
