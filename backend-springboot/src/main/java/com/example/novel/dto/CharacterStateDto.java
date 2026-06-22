package com.example.novel.dto;

import lombok.Data;

import java.time.LocalDateTime;

public class CharacterStateDto {

    @Data
    public static class CreateRequest {
        private Long characterId;
        private Integer chapterNo;
        private String currentLocation;
        private String physicalState;
        private String mentalState;
        private String knownInformation;
        private String unknownInformation;
        private String relationshipState;
        private String currentGoal;
        private String statusNote;
    }

    @Data
    public static class UpdateRequest {
        private Integer chapterNo;
        private String currentLocation;
        private String physicalState;
        private String mentalState;
        private String knownInformation;
        private String unknownInformation;
        private String relationshipState;
        private String currentGoal;
        private String statusNote;
    }

    @Data
    public static class Response {
        private Long id;
        private Long projectId;
        private Long characterId;
        private String characterName;
        private Integer chapterNo;
        private String currentLocation;
        private String physicalState;
        private String mentalState;
        private String knownInformation;
        private String unknownInformation;
        private String relationshipState;
        private String currentGoal;
        private String statusNote;
        private LocalDateTime createdAt;
    }
}
