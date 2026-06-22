package com.example.novel.dto;

import lombok.Data;

@Data
public class AiApplyCommitResponse {
    private String status;
    private ApplyCommitStats updated;
}
