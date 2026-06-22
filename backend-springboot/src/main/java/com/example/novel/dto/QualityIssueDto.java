package com.example.novel.dto;

import lombok.Data;

@Data
public class QualityIssueDto {
    private Long id;
    private String issueType;
    private String severity;
    private String location;
    private String description;
    private String suggestion;
    private String status;
}
