package com.example.novel.dto;

import lombok.Data;

@Data
public class AiWriteChapterResponse {
    private Long chapterId;
    private Long versionId;
    private String status;
    private String jobId;
}
