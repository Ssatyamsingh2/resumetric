package com.satyam.resumetric.repository;

import com.satyam.resumetric.entity.ResumeAnalysis;
import com.satyam.resumetric.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ResumeAnalysisRepository extends JpaRepository<ResumeAnalysis, Long> {
    List<ResumeAnalysis> findByUserOrderByCreatedAtDesc(User user);
}
