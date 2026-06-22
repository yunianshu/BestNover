package com.example.novel.dto;

import com.example.novel.enums.ChapterVersionStatus;
import com.example.novel.enums.ChapterVersionType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

public class ChapterVersionDto {

    @Data
    public static class CreateRequest {
        @NotNull
        private Long chapterId;
        @NotBlank
        private String content;
        private ChapterVersionType versionType;
        private String changeSummary;
        private Integer qualityScore;
        private String createdBy;
    }

    @Data
    public static class UpdateRequest {
        private String content;
        private ChapterVersionType versionType;
        private String changeSummary;
        private Integer qualityScore;
        private ChapterVersionStatus status;
    }

    @Data
    public static class Response {
        private Long id;
        private Long chapterId;
        private Integer versionNo;
        private ChapterVersionType versionType;
        private String content;
        private String changeSummary;
        private Integer qualityScore;
        private ChapterVersionStatus status;
        private String createdBy;
        private LocalDateTime createdAt;
    }
}
