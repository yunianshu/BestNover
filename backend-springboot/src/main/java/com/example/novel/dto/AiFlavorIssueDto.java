package com.example.novel.dto;

import lombok.Data;

@Data
public class AiFlavorIssueDto {
    private Long id;
    private String issueType;
    private String severity;
    private String location;
    private String originalText;
    private String problem;
    private String suggestion;
    private String revisedText;
    private String status;
}
