package com.satyam.resumetric.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobListingResponse {

    private String title;
    private String company;
    private String location;
    private String redirectUrl;
    private String salaryRange;
    private String postedAt;

    private int matchScore;
    private List<String> matchedSkills;
}