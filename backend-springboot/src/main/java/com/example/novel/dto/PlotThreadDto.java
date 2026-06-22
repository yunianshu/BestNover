package com.example.novel.dto;

import com.example.novel.enums.PlotThreadStatus;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

public class PlotThreadDto {

    @Data
    public static class CreateRequest {
        private String code;
        @NotBlank
        private String title;
        private String threadType;
        private String description;
        private Integer startChapterNo;
        private Integer expectedEndChapterNo;
        private Integer actualEndChapterNo;
        private PlotThreadStatus currentStatus;
        private String relatedCharacters;
        private String relatedForeshadowings;
        private String notes;
    }

    @Data
    public static class UpdateRequest {
        private String code;
        private String title;
        private String threadType;
        private String description;
        private Integer startChapterNo;
        private Integer expectedEndChapterNo;
        private Integer actualEndChapterNo;
        private PlotThreadStatus currentStatus;
        private String relatedCharacters;
        private String relatedForeshadowings;
        private String notes;
    }

    @Data
    public static class Response {
        private Long id;
        private Long projectId;
        private String code;
        private String title;
        private String threadType;
        private String description;
        private Integer startChapterNo;
        private Integer expectedEndChapterNo;
        private Integer actualEndChapterNo;
        private PlotThreadStatus currentStatus;
        private String relatedCharacters;
        private String relatedForeshadowings;
        private String notes;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
