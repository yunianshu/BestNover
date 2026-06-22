package com.example.novel.dto;

import lombok.Data;

@Data
public class JobResultRequest {
    private String status;
    private String resultType;
    private Object payload;
    private String error;
}
