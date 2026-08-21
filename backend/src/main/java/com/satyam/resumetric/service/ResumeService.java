package com.satyam.resumetric.service;

import com.satyam.resumetric.dto.JobListingResponse;
import com.satyam.resumetric.dto.ResumeAnalysisResponse;
import com.satyam.resumetric.entity.ResumeAnalysis;
import com.satyam.resumetric.entity.User;
import com.satyam.resumetric.exception.BadRequestException;
import com.satyam.resumetric.repository.ResumeAnalysisRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ResumeService {

    private static final long MAX_FILE_SIZE_BYTES = 5 * 1024 * 1024; // 5MB

    private final ResumeTextExtractor textExtractor;
    private final GeminiAnalysisService geminiService;
    private final AdzunaJobService jobService;
    private final ResumeAnalysisRepository resumeRepository;

    @Transactional
    public ResumeAnalysisResponse analyzeAndSave(MultipartFile file, User user) {
        if (file.isEmpty()) {
            throw new BadRequestException("Please select a resume file to upload");
        }
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("File is too large. Max size is 5MB");
        }

        String text = textExtractor.extract(file);
        if (text.isBlank()) {
            throw new BadRequestException("Could not extract any text from this file. Try a different format.");
        }

        GeminiAnalysisService.AnalysisResult result = geminiService.analyze(text);

        ResumeAnalysis analysis = ResumeAnalysis.builder()
                .user(user)
                .originalFilename(file.getOriginalFilename())
                .extractedText(text)
                .overallScore(result.overallScore())
                .strengths(result.strengths())
                .weaknesses(result.weaknesses())
                .suggestions(result.suggestions())
                .detectedSkills(result.detectedSkills())
                .build();

        analysis = resumeRepository.save(analysis);
        return toResponse(analysis);
    }

    public List<ResumeAnalysisResponse> history(User user) {
        return resumeRepository.findByUserOrderByCreatedAtDesc(user)
                .stream().map(this::toResponse).toList();
    }

   public List<JobListingResponse> matchingJobs(
        Long analysisId,
        User user,
        String country,
        String location
) {
    ResumeAnalysis analysis = resumeRepository.findById(analysisId)
            .orElseThrow(() -> new BadRequestException("Analysis not found"));

    if (!analysis.getUser().getId().equals(user.getId())) {
        throw new BadRequestException("You don't have access to this analysis");
    }

    return jobService.findMatchingJobs(
            analysis.getDetectedSkills(),
            country,
            location
    );
}

    private ResumeAnalysisResponse toResponse(ResumeAnalysis a) {
        return ResumeAnalysisResponse.builder()
                .id(a.getId())
                .originalFilename(a.getOriginalFilename())
                .overallScore(a.getOverallScore())
                .strengths(a.getStrengths())
                .weaknesses(a.getWeaknesses())
                .suggestions(a.getSuggestions())
                .detectedSkills(a.getDetectedSkills())
                .createdAt(a.getCreatedAt())
                .build();
    }
}
