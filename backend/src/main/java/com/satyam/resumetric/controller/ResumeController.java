package com.satyam.resumetric.controller;

import com.satyam.resumetric.dto.JobListingResponse;
import com.satyam.resumetric.dto.ResumeAnalysisResponse;
import com.satyam.resumetric.entity.User;
import com.satyam.resumetric.service.ResumeService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/resume")
@RequiredArgsConstructor
public class ResumeController {

    private final ResumeService resumeService;

    @PostMapping(value = "/analyze", consumes = "multipart/form-data")
    public ResponseEntity<ResumeAnalysisResponse> analyze(@RequestParam("file") MultipartFile file,
                                                            @AuthenticationPrincipal User user) {
        return ResponseEntity.ok(resumeService.analyzeAndSave(file, user));
    }

    @GetMapping("/history")
    public ResponseEntity<List<ResumeAnalysisResponse>> history(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(resumeService.history(user));
    }

   @GetMapping("/{id}/jobs")
public ResponseEntity<List<JobListingResponse>> jobs(
        @PathVariable Long id,
        @RequestParam(defaultValue = "in") String country,
        @RequestParam(required = false) String location,
        @AuthenticationPrincipal User user
) {
    return ResponseEntity.ok(
            resumeService.matchingJobs(id, user, country, location)
    );
}
}
