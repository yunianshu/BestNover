package com.example.novel.service;

import com.example.novel.domain.Task;
import com.example.novel.dto.TaskDto;
import com.example.novel.enums.TaskStatus;
import com.example.novel.exception.NotFoundException;
import com.example.novel.repository.ProjectRepository;
import com.example.novel.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final ProjectRepository projectRepository;

    @Transactional
    public TaskDto.Response create(Long projectId, TaskDto.CreateRequest request) {
        projectRepository.findById(projectId)
            .orElseThrow(() -> new NotFoundException("Project not found: " + projectId));
        Task task = new Task();
        task.setProjectId(projectId);
        task.setTaskType(request.getTaskType());
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setPriority(request.getPriority());
        task.setStatus(TaskStatus.pending);
        task.setRelatedChapterNo(request.getRelatedChapterNo());
        task.setRelatedCharacterIds(request.getRelatedCharacterIds());
        task.setRelatedForeshadowingIds(request.getRelatedForeshadowingIds());
        task.setDueChapterNo(request.getDueChapterNo());
        return toResponse(taskRepository.save(task));
    }

    @Transactional(readOnly = true)
    public List<TaskDto.Response> listByProject(Long projectId) {
        return taskRepository.findByProjectIdOrderByCreatedAtDesc(projectId).stream()
            .map(this::toResponse).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public TaskDto.Response get(Long id) {
        return toResponse(findById(id));
    }

    @Transactional
    public TaskDto.Response update(Long id, TaskDto.UpdateRequest request) {
        Task task = findById(id);
        if (request.getTaskType() != null) task.setTaskType(request.getTaskType());
        if (request.getTitle() != null) task.setTitle(request.getTitle());
        if (request.getDescription() != null) task.setDescription(request.getDescription());
        if (request.getPriority() != null) task.setPriority(request.getPriority());
        if (request.getStatus() != null) task.setStatus(request.getStatus());
        if (request.getRelatedChapterNo() != null) task.setRelatedChapterNo(request.getRelatedChapterNo());
        if (request.getRelatedCharacterIds() != null) task.setRelatedCharacterIds(request.getRelatedCharacterIds());
        if (request.getRelatedForeshadowingIds() != null) task.setRelatedForeshadowingIds(request.getRelatedForeshadowingIds());
        if (request.getDueChapterNo() != null) task.setDueChapterNo(request.getDueChapterNo());
        return toResponse(taskRepository.save(task));
    }

    @Transactional
    public void delete(Long id) {
        taskRepository.delete(findById(id));
    }

    @Transactional
    public TaskDto.Response complete(Long id, TaskDto.CompleteRequest request) {
        Task task = findById(id);
        task.setStatus(TaskStatus.completed);
        if (request != null && request.getResult() != null) task.setResult(request.getResult());
        return toResponse(taskRepository.save(task));
    }

    public Task findById(Long id) {
        return taskRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Task not found: " + id));
    }

    public TaskDto.Response toResponse(Task task) {
        TaskDto.Response dto = new TaskDto.Response();
        dto.setId(task.getId());
        dto.setProjectId(task.getProjectId());
        dto.setTaskType(task.getTaskType());
        dto.setTitle(task.getTitle());
        dto.setDescription(task.getDescription());
        dto.setPriority(task.getPriority());
        dto.setStatus(task.getStatus());
        dto.setRelatedChapterNo(task.getRelatedChapterNo());
        dto.setRelatedCharacterIds(task.getRelatedCharacterIds());
        dto.setRelatedForeshadowingIds(task.getRelatedForeshadowingIds());
        dto.setDueChapterNo(task.getDueChapterNo());
        dto.setResult(task.getResult());
        dto.setCreatedAt(task.getCreatedAt());
        dto.setUpdatedAt(task.getUpdatedAt());
        return dto;
    }
}
