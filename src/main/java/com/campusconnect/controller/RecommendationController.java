package com.campusconnect.controller;

import com.campusconnect.domain.Student;
import com.campusconnect.dto.RecommendationResponse;
import com.campusconnect.security.CurrentUserService;
import com.campusconnect.service.RecommendationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/recommendations")
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final CurrentUserService currentUserService;

    public RecommendationController(RecommendationService recommendationService,
                                    CurrentUserService currentUserService) {
        this.recommendationService = recommendationService;
        this.currentUserService = currentUserService;
    }

    /**
     * Personalized recommendations for the signed-in student. Delegates to the external
     * FastAPI ML service when reachable, otherwise returns a popular-products fallback.
     */
    @GetMapping
    public RecommendationResponse forCurrentStudent(@RequestParam(required = false) Integer topK) {
        Student student = currentUserService.requireCurrentStudent();
        return recommendationService.recommendFor(student, topK);
    }
}
