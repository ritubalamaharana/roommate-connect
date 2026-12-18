package com.roommateconnect.dto;

import java.util.List;

public record OwnerDashboardResponse(Listings listings, Visits visits, List<VisitResponse> recentVisitRequests) {

    public record Listings(long total, long available, long filled, long paused,
                           long unverified, long verified, long rejected) {
    }

    public record Visits(long total, long pending, long upcomingAccepted) {
    }
}