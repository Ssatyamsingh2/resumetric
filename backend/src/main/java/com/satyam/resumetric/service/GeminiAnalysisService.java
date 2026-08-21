package com.satyam.resumetric.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * Calls Google Gemini's generateContent endpoint with a structured prompt and
 * parses the model's JSON response into a scoring breakdown.
 * Docs: https://ai.google.dev/gemini-api/docs
 */
@Service
@Slf4j
public class GeminiAnalysisService {

    @Value("${gemini.api-key}")
    private String apiKey;

    @Value("${gemini.model:gemini-1.5-flash}")
    private String model;

    private final RestTemplate restTemplate = new RestTemplate();
    private final ObjectMapper mapper = new ObjectMapper();

    public record AnalysisResult(
            int overallScore,
            String strengths,
            String weaknesses,
            String suggestions,
            String detectedSkills
    ) {}

    public AnalysisResult analyze(String resumeText) {
        String prompt = buildPrompt(resumeText);
        String url = "https://generativelanguage.googleapis.com/v1beta/models/"
                + model + ":generateContent?key=" + apiKey;

        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of(
                        "parts", List.of(Map.of("text", prompt))
                )),
                "generationConfig", Map.of(
                        "temperature", 0.4,
                        "responseMimeType", "application/json"
                )
        );

        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<String> request = new HttpEntity<>(mapper.writeValueAsString(body), headers);

            String response = restTemplate.postForObject(url, request, String.class);
            JsonNode root = mapper.readTree(response);
            String text = root.path("candidates").get(0)
                    .path("content").path("parts").get(0)
                    .path("text").asText();

            JsonNode result = mapper.readTree(text);
            return new AnalysisResult(
                    result.path("overallScore").asInt(0),
                    result.path("strengths").asText(""),
                    result.path("weaknesses").asText(""),
                    result.path("suggestions").asText(""),
                    result.path("detectedSkills").asText("")
            );
        } catch (Exception e) {
            log.error("Gemini analysis failed: {}", e.getMessage());
            throw new RuntimeException("AI analysis failed. Check your Gemini API key/quota and try again.");
        }
    }

    private String buildPrompt(String resumeText) {
        return """
                You are an experienced technical recruiter reviewing a resume for a
                software engineering role. Analyze the resume text below and respond
                with ONLY a JSON object matching this exact shape, no markdown fences:

                {
                  "overallScore": <integer 0-100>,
                  "strengths": "<2-4 sentences on what's strong>",
                  "weaknesses": "<2-4 sentences on gaps or weak areas>",
                  "suggestions": "<3-5 concrete, actionable improvements, semicolon separated>",
                  "detectedSkills": "<comma-separated list of technical skills found>"
                }

                Score on: clarity and structure, quantified impact/metrics in bullet
                points, relevance of skills to modern software roles, and overall
                professionalism. Be honest and specific, not generic.

                RESUME TEXT:
                %s
                """.formatted(resumeText);
    }
}
