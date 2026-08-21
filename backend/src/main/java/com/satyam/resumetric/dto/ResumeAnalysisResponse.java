package com.satyam.resumetric.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
public class ResumeAnalysisResponse {
    private Long id;
    private String originalFilename;
    private Integer overallScore;
    private String strengths;
    private String weaknesses;
    private String suggestions;
    private String detectedSkills;
    private LocalDateTime createdAt;
}
