package com.example.novel.service;

import com.example.novel.domain.Bible;
import com.example.novel.dto.BibleDto;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.BibleRepository;
import com.example.novel.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BibleService {

    private final BibleRepository bibleRepository;
    private final ProjectRepository projectRepository;

    @Transactional
    public BibleDto.Response create(Long projectId, BibleDto.CreateRequest request) {
        projectRepository.findById(projectId)
            .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));
        Bible bible = new Bible();
        bible.setProjectId(projectId);
        bible.setSectionType(request.getSectionType());
        bible.setTitle(request.getTitle());
        bible.setContent(request.getContent());
        bible.setPriority(request.getPriority() != null ? request.getPriority() : 0);
        bible.setIsLocked(request.getIsLocked() != null ? request.getIsLocked() : false);
        return toResponse(bibleRepository.save(bible));
    }

    @Transactional(readOnly = true)
    public List<BibleDto.Response> listByProject(Long projectId) {
        return bibleRepository.findByProjectIdOrderByPriorityDesc(projectId).stream()
            .map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional
    public BibleDto.Response update(Long id, BibleDto.UpdateRequest request) {
        Bible bible = bibleRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Bible not found: " + id));
        if (request.getSectionType() != null) bible.setSectionType(request.getSectionType());
        if (request.getTitle() != null) bible.setTitle(request.getTitle());
        if (request.getContent() != null) bible.setContent(request.getContent());
        if (request.getPriority() != null) bible.setPriority(request.getPriority());
        if (request.getIsLocked() != null) bible.setIsLocked(request.getIsLocked());
        return toResponse(bibleRepository.save(bible));
    }

    public BibleDto.Response toResponse(Bible bible) {
        BibleDto.Response dto = new BibleDto.Response();
        dto.setId(bible.getId());
        dto.setProjectId(bible.getProjectId());
        dto.setSectionType(bible.getSectionType());
        dto.setTitle(bible.getTitle());
        dto.setContent(bible.getContent());
        dto.setPriority(bible.getPriority());
        dto.setIsLocked(bible.getIsLocked());
        dto.setCreatedAt(bible.getCreatedAt());
        dto.setUpdatedAt(bible.getUpdatedAt());
        return dto;
    }
}
