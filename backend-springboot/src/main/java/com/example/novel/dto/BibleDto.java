package com.example.novel.dto;

import lombok.Data;

import java.time.LocalDateTime;

public class BibleDto {

    @Data
    public static class CreateRequest {
        private String sectionType;
        private String title;
        private String content;
        private Integer priority;
        private Boolean isLocked;
    }

    @Data
    public static class UpdateRequest {
        private String sectionType;
        private String title;
        private String content;
        private Integer priority;
        private Boolean isLocked;
    }

    @Data
    public static class Response {
        private Long id;
        private Long projectId;
        private String sectionType;
        private String title;
        private String content;
        private Integer priority;
        private Boolean isLocked;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
