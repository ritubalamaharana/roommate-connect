package com.roommateconnect.dto;

import java.util.List;

public record MatchResult(double totalScore, Category category, List<Component> components) {

    public enum Category { EXCELLENT, GOOD, MODERATE, LOWER }

    public record Component(String factor, int weightPercent, double score, String reason) {
    }

    public static Category categoryFor(double score) {
        if (score >= 85) {
            return Category.EXCELLENT;
        }
        if (score >= 70) {
            return Category.GOOD;
        }
        if (score >= 50) {
            return Category.MODERATE;
        }
        return Category.LOWER;
    }
}