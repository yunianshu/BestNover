package com.example.novel.dto;

import com.example.novel.enums.TaskPriority;
import com.example.novel.enums.TaskStatus;
import com.example.novel.enums.TaskType;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

public class TaskDto {

    @Data
    public static class CreateRequest {
        private TaskType taskType;
        @NotBlank
        private String title;
        private String description;
        private TaskPriority priority;
        private Integer relatedChapterNo;
        private String relatedCharacterIds;
        private String relatedForeshadowingIds;
        private Integer dueChapterNo;
    }

    @Data
    public static class UpdateRequest {
        private TaskType taskType;
        private String title;
        private String description;
        private TaskPriority priority;
        private TaskStatus status;
        private Integer relatedChapterNo;
        private String relatedCharacterIds;
        private String relatedForeshadowingIds;
        private Integer dueChapterNo;
        private String result;
    }

    @Data
    public static class CompleteRequest {
        private String result;
    }

    @Data
    public static class Response {
        private Long id;
        private Long projectId;
        private TaskType taskType;
        private String title;
        private String description;
        private TaskPriority priority;
        private TaskStatus status;
        private Integer relatedChapterNo;
        private String relatedCharacterIds;
        private String relatedForeshadowingIds;
        private Integer dueChapterNo;
        private String result;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
