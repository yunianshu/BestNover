package com.example.novel.dto;

import com.example.novel.enums.ChapterStatus;
import lombok.Data;

import java.time.LocalDateTime;

public class ChapterDto {

    @Data
    public static class CreateRequest {
        private Integer volumeNo;
        private Integer chapterNo;
        private String title;
        private String content;
        private String summary;
        private ChapterStatus status;
    }

    @Data
    public static class UpdateRequest {
        private Integer volumeNo;
        private Integer chapterNo;
        private String title;
        private String content;
        private String summary;
        private ChapterStatus status;
    }

    @Data
    public static class Response {
        private Long id;
        private Long projectId;
        private Integer volumeNo;
        private Integer chapterNo;
        private String title;
        private String content;
        private Integer wordCount;
        private String summary;
        private ChapterStatus status;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }
}
