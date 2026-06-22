package com.example.novel.dto;

import lombok.Data;

@Data
public class JobStatusResponse {
    private String jobId;
    private String type;
    private String status;
    private String progress;
    private Object payload;
    private String error;
}
