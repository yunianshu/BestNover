package com.example.novel.dto;

import com.example.novel.enums.ProjectStatus;
import lombok.Data;

import java.time.LocalDateTime;

public class ProjectDto {

    @Data
    public static class CreateRequest {
        private String name;
        private String genre;
        private String style;
        private Long targetWords;
    }

    @Data
    public static class UpdateRequest {
        private String name;
        private String genre;
        private String style;
        private Long targetWords;
        private Long currentWords;
        private ProjectStatus status;
    }

    @Data
    public static class Response {
        private Long id;
        private String name;
        private String genre;
        private String style;
        private Long targetWords;
        private Long currentWords;
        private ProjectStatus status;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
