package com.roommateconnect.dto;

public record AdminStatsResponse(Users users, Listings listings, long openReports, Activity activity) {

    public record Users(long total, long active, long suspended) {
    }

    public record Listings(long total, long unverified, long verified, long rejected) {
    }

    public record Activity(long groups, long connectionRequests, long visitRequests, long messages) {
    }
}