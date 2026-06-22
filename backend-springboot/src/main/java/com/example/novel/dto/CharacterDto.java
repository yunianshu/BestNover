package com.example.novel.dto;

import lombok.Data;

import java.time.LocalDateTime;

public class CharacterDto {

    @Data
    public static class CreateRequest {
        private String name;
        private String alias;
        private String roleType;
        private String description;
        private String personality;
        private String motivation;
        private String secrets;
        private String speechStyle;
        private String dialogueStyle;
        private String forbiddenChanges;
    }

    @Data
    public static class UpdateRequest {
        private String name;
        private String alias;
        private String roleType;
        private String description;
        private String personality;
        private String motivation;
        private String secrets;
        private String speechStyle;
        private String dialogueStyle;
        private String forbiddenChanges;
    }

    @Data
    public static class Response {
        private Long id;
        private Long projectId;
        private String name;
        private String alias;
        private String roleType;
        private String description;
        private String personality;
        private String motivation;
        private String secrets;
        private String speechStyle;
        private String dialogueStyle;
        private String forbiddenChanges;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
