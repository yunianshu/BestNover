package com.example.novel.dto;

import lombok.Data;

@Data
public class AiExtractCommitRequest {
    private Long chapterId;
    private Long versionId;
}
