package com.example.novel.dto;

import lombok.Data;

@Data
public class AiWriteChapterRequest {
    private Long contextPackId;
    private Integer chapterNo;
    private String mode;
}
