package com.satyam.resumetric.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.satyam.resumetric.dto.JobListingResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
public class AdzunaJobService {

    private static final int MAX_RESULTS = 8;
    private static final int MAX_JOB_AGE_DAYS = 30;

    /*
     * Core technical skills.
     * These are intentionally more important than peripheral skills.
     */
    private static final Map<String, Integer> CORE_SKILL_WEIGHTS =
            createCoreSkillWeights();

    @Value("${adzuna.app-id}")
    private String appId;

    @Value("${adzuna.app-key}")
    private String appKey;

    @Value("${adzuna.country:in}")
    private String defaultCountry;

    private final RestTemplate restTemplate = new RestTemplate();

    public List<JobListingResponse> findMatchingJobs(
            String skillsCsv,
            String country,
            String location
    ) {
        String selectedCountry =
                country == null || country.isBlank()
                        ? defaultCountry
                        : country.trim().toLowerCase();

        List<String> resumeSkills = parseSkills(skillsCsv);
        List<String> queries = buildSearchQueries(resumeSkills);

        for (String query : queries) {
            List<JobListingResponse> jobs =
                    searchAdzuna(
                            query,
                            selectedCountry,
                            location,
                            resumeSkills
                    );

            if (!jobs.isEmpty()) {
                jobs.sort(
                        Comparator
                                .comparing(
                                        JobListingResponse::getMatchScore,
                                        Comparator.reverseOrder()
                                )
                                .thenComparing(
                                        JobListingResponse::getPostedAt,
                                        Comparator.nullsLast(
                                                Comparator.reverseOrder()
                                        )
                                )
                );

                return jobs.stream()
                        .limit(MAX_RESULTS)
                        .collect(Collectors.toList());
            }

            log.info(
                    "No recent jobs found for query='{}', country='{}', location='{}'",
                    query,
                    selectedCountry,
                    location
            );
        }

        return new ArrayList<>();
    }

    private List<JobListingResponse> searchAdzuna(
            String query,
            String country,
            String location,
            List<String> resumeSkills
    ) {
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromUriString(
                        "https://api.adzuna.com/v1/api/jobs/{country}/search/1"
                )
                .queryParam("app_id", appId)
                .queryParam("app_key", appKey)
                .queryParam("results_per_page", 20)
                .queryParam("what", query)
                .queryParam("sort_by", "date")
                .queryParam("content-type", "application/json");

        if (location != null && !location.isBlank()) {
            builder.queryParam("where", location.trim());
        }

        String url = builder
                .buildAndExpand(country)
                .toUriString();

        List<JobListingResponse> jobs = new ArrayList<>();

        try {
            JsonNode root =
                    restTemplate.getForObject(url, JsonNode.class);

            if (root == null) {
                return jobs;
            }

            Instant cutoff = Instant.now()
                    .minusSeconds(
                            MAX_JOB_AGE_DAYS * 24L * 60L * 60L
                    );

            for (JsonNode job : root.path("results")) {

                String created =
                        job.path("created").asText("");

                Instant createdAt =
                        parseCreatedAt(created);

                if (createdAt == null
                        || createdAt.isBefore(cutoff)) {
                    continue;
                }

                String title =
                        job.path("title").asText("");

                String description =
                        job.path("description").asText("");
			
			

                String searchableText =
                        normalizeText(
                                title + " " + description
                        );

                List<String> matchedSkills =
                        findMatchedSkills(
                                resumeSkills,
                                searchableText
                        );

                int matchScore =
                        calculateMatchScore(
                                resumeSkills,
                                matchedSkills,
                                title,
                                createdAt
                        );

                String salaryRange =
                        job.has("salary_min")
                                && job.has("salary_max")
                                ? Math.round(
                                        job.path("salary_min")
                                                .asDouble()
                                )
                                + " - "
                                + Math.round(
                                        job.path("salary_max")
                                                .asDouble()
                                )
                                : "Not disclosed";

                jobs.add(
                        JobListingResponse.builder()
                                .title(title)
                                .company(
                                        job.path("company")
                                                .path("display_name")
                                                .asText("Unknown")
                                )
                                .location(
                                        job.path("location")
                                                .path("display_name")
                                                .asText("")
                                )
                                .redirectUrl(
                                        job.path("redirect_url")
                                                .asText()
                                )
                                .salaryRange(salaryRange)
                                .postedAt(created)
                                .matchScore(matchScore)
                                .matchedSkills(matchedSkills)
                                .build()
                );
            }

        } catch (Exception e) {
            log.error(
                    "Adzuna job fetch failed: {}",
                    e.getMessage(),
                    e
            );
        }

        return jobs;
    }

    /*
     * Final match score:
     *
     * 60 points = core technical skill relevance
     * 30 points = role/title alignment
     * 10 points = freshness
     *
     * Total = 100
     */
    private int calculateMatchScore(
            List<String> resumeSkills,
            List<String> matchedSkills,
            String jobTitle,
            Instant postedAt
    ) {
        double totalRelevantWeight = 0.0;
        double matchedWeight = 0.0;

        for (String skill : resumeSkills) {
            String normalized =
                    normalizeSkill(skill);

            Integer weight =
                    CORE_SKILL_WEIGHTS.get(normalized);

            if (weight == null) {
                continue;
            }

            totalRelevantWeight += weight;

            if (containsNormalizedSkill(
                    matchedSkills,
                    normalized
            )) {
                matchedWeight += weight;
            }
        }

        int freshnessScore =
                calculateFreshnessScore(postedAt);

        if (totalRelevantWeight == 0) {
            return Math.min(
                    100,
                    roleOnlyScore(jobTitle)
                            + freshnessScore
            );
        }

        int skillScore =
                (int) Math.round(
                        (matchedWeight
                                / totalRelevantWeight)
                                * 60
                );

        int roleScore =
                calculateRoleScore(
                        resumeSkills,
                        jobTitle
                );

        return Math.min(
                100,
                skillScore
                        + roleScore
                        + freshnessScore
        );
    }

    /*
     * Freshness:
     * Day 0  -> 10 points
     * Day 15 -> about 5 points
     * Day 30 -> 0 points
     */
    private int calculateFreshnessScore(
            Instant postedAt
    ) {
        if (postedAt == null) {
            return 0;
        }

        long ageDays =
                Duration
                        .between(
                                postedAt,
                                Instant.now()
                        )
                        .toDays();

        if (ageDays <= 0) {
            return 10;
        }

        if (ageDays >= MAX_JOB_AGE_DAYS) {
            return 0;
        }

        return (int) Math.round(
                10.0
                        * (MAX_JOB_AGE_DAYS - ageDays)
                        / MAX_JOB_AGE_DAYS
        );
    }

    /*
     * Role alignment can contribute up to 30 points.
     */
    private int calculateRoleScore(
            List<String> resumeSkills,
            String jobTitle
    ) {
        String title =
                normalizeText(jobTitle);

        boolean hasJava =
                containsResumeSkill(
                        resumeSkills,
                        "java"
                );

        boolean hasSpringBoot =
                containsResumeSkill(
                        resumeSkills,
                        "spring boot"
                );

        boolean hasReact =
                containsResumeSkill(
                        resumeSkills,
                        "react"
                );

        boolean hasJavaScript =
                containsResumeSkill(
                        resumeSkills,
                        "javascript"
                );

        int roleScore = 0;

        if (hasJava && title.contains("java")) {
            roleScore += 15;
        }

        if (hasJava && (
                title.contains("backend")
                        || title.contains("back end")
                        || title.contains("software engineer")
                        || title.contains("software developer")
        )) {
            roleScore += 5;
        }

        if ((hasJava
                || hasReact
                || hasJavaScript)
                && title.contains("full stack")) {
            roleScore += 5;
        }

        if (hasSpringBoot
                && (
                title.contains("spring boot")
                        || title.contains("spring")
        )) {
            roleScore += 5;
        }

        return Math.min(roleScore, 30);
    }

    /*
     * Fallback when the resume has no weighted core skills.
     */
    private int roleOnlyScore(
            String jobTitle
    ) {
        String title =
                normalizeText(jobTitle);

        int score = 10;

        if (title.contains("java")) {
            score += 15;
        }

        if (title.contains("full stack")) {
            score += 10;
        }

        if (title.contains("backend")
                || title.contains("software engineer")
                || title.contains("software developer")) {
            score += 5;
        }

        return Math.min(score, 30);
    }

    private boolean containsResumeSkill(
            List<String> resumeSkills,
            String target
    ) {
        String normalizedTarget =
                normalizeSkill(target);

        return resumeSkills.stream()
                .map(this::normalizeSkill)
                .anyMatch(
                        normalizedTarget::equals
                );
    }

    private boolean containsNormalizedSkill(
            List<String> matchedSkills,
            String normalizedSkill
    ) {
        return matchedSkills.stream()
                .map(this::normalizeSkill)
                .anyMatch(
                        normalizedSkill::equals
                );
    }

    private List<String> findMatchedSkills(
            List<String> resumeSkills,
            String jobText
    ) {
        List<String> matched =
                new ArrayList<>();

        for (String skill : resumeSkills) {
            String normalizedSkill =
                    normalizeSkill(skill);

            boolean found =
                    aliasesFor(normalizedSkill)
                            .stream()
                            .anyMatch(
                                    jobText::contains
                            );

            if (found) {
                matched.add(
                        displaySkill(normalizedSkill)
                );
            }
        }

        return matched.stream()
                .distinct()
                .collect(Collectors.toList());
    }

    private List<String> parseSkills(
            String skillsCsv
    ) {
        if (skillsCsv == null
                || skillsCsv.isBlank()) {
            return List.of();
        }

        return Arrays.stream(
                        skillsCsv.split(",")
                )
                .map(String::trim)
                .filter(
                        skill -> !skill.isBlank()
                )
                .map(this::normalizeSkill)
                .distinct()
                .collect(Collectors.toList());
    }

    private List<String> buildSearchQueries(
            List<String> skills
    ) {
        List<String> queries =
                new ArrayList<>();

        boolean java =
                containsAny(
                        skills,
                        "java",
                        "core java",
                        "spring boot",
                        "jdbc"
                );

        boolean springBoot =
                containsAny(
                        skills,
                        "spring boot"
                );

        boolean react =
                containsAny(
                        skills,
                        "react",
                        "react.js",
                        "javascript"
                );

        boolean sql =
                containsAny(
                        skills,
                        "sql",
                        "mysql"
                );

        if (java && springBoot) {
            queries.add(
                    "Java Spring Boot Developer"
            );
        }

        if (java && react) {
            queries.add(
                    "Java Full Stack Developer"
            );
        }

        if (java && sql) {
            queries.add(
                    "Java Backend Developer"
            );
        }

        if (java) {
            queries.add(
                    "Java Developer"
            );
        }

        if (react) {
            queries.add(
                    "React Developer"
            );
        }

        queries.add(
                "Software Developer"
        );

        return queries.stream()
                .distinct()
                .toList();
    }

    private boolean containsAny(
            List<String> skills,
            String... values
    ) {
        for (String skill : skills) {
            for (String value : values) {
                if (normalizeSkill(skill)
                        .equals(
                                normalizeSkill(value)
                        )) {
                    return true;
                }
            }
        }

        return false;
    }

    private List<String> aliasesFor(
            String skill
    ) {
        return switch (
                normalizeSkill(skill)
        ) {
            case "java" -> List.of(
                    "java",
                    "core java"
            );

            case "spring boot" -> List.of(
                    "spring boot",
                    "spring framework",
                    "spring"
            );

            case "react" -> List.of(
                    "react",
                    "react.js",
                    "reactjs"
            );

            case "javascript" -> List.of(
                    "javascript",
                    "js"
            );

            case "mysql" -> List.of(
                    "mysql",
                    "my sql",
                    "sql"
            );

            case "sql" -> List.of(
                    "sql",
                    "mysql"
            );

            case "rest api" -> List.of(
                    "rest api",
                    "restful",
                    "rest services",
                    "rest"
            );

            case "jdbc" -> List.of(
                    "jdbc"
            );

            case "git" -> List.of(
                    "git"
            );

            case "github" -> List.of(
                    "github"
            );

            default -> List.of(
                    normalizeText(skill)
            );
        };
    }

    private String normalizeSkill(
            String skill
    ) {
        String normalized =
                skill
                        .toLowerCase(
                                Locale.ROOT
                        )
                        .trim();

        return switch (normalized) {
            case "core java" -> "java";

            case "react.js",
                    "reactjs" -> "react";

            case "rest apis",
                    "rest api",
                    "restful api" ->
                    "rest api";

            case "spring",
                    "spring framework" ->
                    "spring boot";

            case "my sql" -> "mysql";

            default -> normalized;
        };
    }

    private String displaySkill(
            String skill
    ) {
        return switch (
                normalizeSkill(skill)
        ) {
            case "java" -> "Java";
            case "spring boot" ->
                    "Spring Boot";
            case "mysql" -> "MySQL";
            case "sql" -> "SQL";
            case "rest api" ->
                    "REST APIs";
            case "react" -> "React";
            case "javascript" ->
                    "JavaScript";
            case "jdbc" -> "JDBC";
            case "git" -> "Git";
            case "github" -> "GitHub";
            default -> skill;
        };
    }

    private String normalizeText(
            String text
    ) {
        if (text == null) {
            return "";
        }

        return text
                .toLowerCase(Locale.ROOT)
                .replaceAll(
                        "[^a-z0-9+#.]+",
                        " "
                )
                .replaceAll(
                        "\\s+",
                        " "
                )
                .trim();
    }

    private Instant parseCreatedAt(
            String created
    ) {
        if (created == null
                || created.isBlank()) {
            return null;
        }

        try {
            return OffsetDateTime
                    .parse(created)
                    .toInstant();

        } catch (Exception e) {
            log.warn(
                    "Could not parse Adzuna created date: {}",
                    created
            );

            return null;
        }
    }

    private static Map<String, Integer>
    createCoreSkillWeights() {

        Map<String, Integer> weights =
                new LinkedHashMap<>();

        weights.put("java", 20);
        weights.put("spring boot", 20);
        weights.put("mysql", 15);
        weights.put("sql", 15);
        weights.put("rest api", 15);
        weights.put("react", 10);
        weights.put("javascript", 10);
        weights.put("jdbc", 5);
        weights.put("git", 5);

        return Map.copyOf(weights);
    }
}