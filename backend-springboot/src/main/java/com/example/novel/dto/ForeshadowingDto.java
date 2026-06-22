package com.example.novel.dto;

import com.example.novel.enums.ForeshadowingStatus;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

public class ForeshadowingDto {

    @Data
    public static class CreateRequest {
        @NotBlank
        private String code;
        @NotBlank
        private String title;
        private String type;
        private Integer plantedChapterNo;
        private ForeshadowingStatus currentStatus;
        private Integer expectedPayoffChapterNo;
        private Integer actualPayoffChapterNo;
        private String payoffMethod;
        private String relatedCharacters;
        private String relatedItems;
        private String riskLevel;
        private String notes;
    }

    @Data
    public static class UpdateRequest {
        private String code;
        private String title;
        private String type;
        private Integer plantedChapterNo;
        private ForeshadowingStatus currentStatus;
        private Integer expectedPayoffChapterNo;
        private Integer actualPayoffChapterNo;
        private String payoffMethod;
        private String relatedCharacters;
        private String relatedItems;
        private String riskLevel;
        private String notes;
    }

    @Data
    public static class Response {
        private Long id;
        private Long projectId;
        private String code;
        private String title;
        private String type;
        private Integer plantedChapterNo;
        private ForeshadowingStatus currentStatus;
        private Integer expectedPayoffChapterNo;
        private Integer actualPayoffChapterNo;
        private String payoffMethod;
        private String relatedCharacters;
        private String relatedItems;
        private String riskLevel;
        private String notes;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
