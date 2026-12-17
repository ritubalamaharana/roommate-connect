package com.roommateconnect.service;

import com.roommateconnect.dto.MatchDetailResponse;
import com.roommateconnect.dto.MatchResult;
import com.roommateconnect.dto.MatchSummary;
import com.roommateconnect.dto.PageResponse;
import com.roommateconnect.dto.PreferencesResponse;
import com.roommateconnect.dto.PublicProfileResponse;
import com.roommateconnect.entity.AccountStatus;
import com.roommateconnect.entity.NearbyLocality;
import com.roommateconnect.entity.ProfileVisibility;
import com.roommateconnect.entity.RoommatePreference;
import com.roommateconnect.entity.User;
import com.roommateconnect.entity.UserProfile;
import com.roommateconnect.exception.BadRequestException;
import com.roommateconnect.exception.NotFoundException;
import com.roommateconnect.repository.ConnectionRequestRepository;
import com.roommateconnect.repository.NearbyLocalityRepository;
import com.roommateconnect.repository.RoommatePreferenceRepository;
import com.roommateconnect.repository.UserBlockRepository;
import com.roommateconnect.repository.UserProfileRepository;
import com.roommateconnect.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    private static final String NOT_FOUND_MESSAGE = "Match not found";
    private static final int CANDIDATE_POOL = 500;
    private static final int MAX_PAGE_SIZE = 50;

    private final ActiveUserService activeUserService;
    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private final RoommatePreferenceRepository preferenceRepository;
    private final NearbyLocalityRepository nearbyRepository;
    private final UserBlockRepository blockRepository;
    private final ConnectionRequestRepository connectionRepository;
    private final MatchingService matchingService;

    private record Scored(UserProfile profile, MatchResult result) {
    }

    @Transactional(readOnly = true)
    public PageResponse<MatchSummary> recommendations(Long userId, double minScore, String city,
                                                      int page, int size) {
        activeUserService.loadActiveUser(userId);
        if (minScore < 0 || minScore > 100) {
            throw new BadRequestException("minScore must be between 0 and 100");
        }
        if (page < 0 || page > 10_000) {
            throw new BadRequestException("Page must be between 0 and 10000");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BadRequestException("Size must be between 1 and " + MAX_PAGE_SIZE);
        }

        UserProfile mine = requireCompleteProfile(userId);
        MatchProfile me = MatchProfile.from(mine, preferenceRepository.findByUserId(userId).orElse(null));
        Set<String> nearby = nearbyPairs(mine.getPreferredCity());
        Set<Long> blocked = blockedWith(userId);
        blocked.addAll(connectionRepository.findRelatedUserIds(userId));
        String cityFilter = blankToNull(city);

        List<UserProfile> candidates = profileRepository
                .findRecommendationCandidates(userId, PageRequest.of(0, CANDIDATE_POOL)).stream()
                .filter(c -> !blocked.contains(c.getUser().getId()))
                .filter(c -> cityFilter == null || cityFilter.equalsIgnoreCase(c.getPreferredCity()))
                .toList();

        Map<Long, RoommatePreference> preferences = candidates.isEmpty() ? Map.of()
                : preferenceRepository.findByUserIdIn(
                        candidates.stream().map(c -> c.getUser().getId()).toList()).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), p -> p));

        List<Scored> scored = candidates.stream()
                .map(c -> new Scored(c, matchingService.calculate(
                        me, MatchProfile.from(c, preferences.get(c.getUser().getId())), nearby)))
                .filter(s -> s.result().totalScore() >= minScore)
                .sorted(Comparator.comparingDouble((Scored s) -> s.result().totalScore()).reversed())
                .toList();

        int from = (int) Math.min((long) page * size, scored.size());
        int to = Math.min(from + size, scored.size());
        List<MatchSummary> items = scored.subList(from, to).stream()
                .map(s -> MatchSummary.from(s.profile(), s.result()))
                .toList();

        return PageResponse.of(items, page, size, scored.size());
    }

    @Transactional(readOnly = true)
    public MatchDetailResponse details(Long viewerId, Long targetId) {
        activeUserService.loadActiveUser(viewerId);
        if (viewerId.equals(targetId)) {
            throw new BadRequestException("You cannot match with yourself");
        }

        UserProfile mine = requireCompleteProfile(viewerId);

        if (blockedWith(viewerId).contains(targetId)) {
            throw new NotFoundException(NOT_FOUND_MESSAGE);
        }

        User target = userRepository.findById(targetId)
                .filter(u -> u.getAccountStatus() == AccountStatus.ACTIVE)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));

        UserProfile theirs = profileRepository.findByUserId(targetId)
                .filter(p -> p.getProfileVisibility() == ProfileVisibility.MEMBERS)
                .filter(UserProfile::isCompleteForMatching)
                .orElseThrow(() -> new NotFoundException(NOT_FOUND_MESSAGE));

        RoommatePreference theirPreference = preferenceRepository.findByUserId(targetId).orElse(null);
        MatchProfile me = MatchProfile.from(mine, preferenceRepository.findByUserId(viewerId).orElse(null));
        MatchProfile other = MatchProfile.from(theirs, theirPreference);

        MatchResult result = matchingService.calculate(me, other, nearbyPairs(mine.getPreferredCity()));

        PreferencesResponse preferences = theirPreference == null
                ? PreferencesResponse.empty() : PreferencesResponse.from(theirPreference);

        return new MatchDetailResponse(PublicProfileResponse.from(target, theirs, preferences), result);
    }

    private UserProfile requireCompleteProfile(Long userId) {
        return profileRepository.findByUserId(userId)
                .filter(UserProfile::isCompleteForMatching)
                .orElseThrow(() -> new BadRequestException(
                        "Complete your profile (occupation, city, budget, move-in date and "
                                + "accommodation type) to see matches"));
    }

    private Set<Long> blockedWith(Long userId) {
        Set<Long> ids = new HashSet<>(blockRepository.findIdsBlockedBy(userId));
        ids.addAll(blockRepository.findIdsBlocking(userId));
        return ids;
    }

    private Set<String> nearbyPairs(String city) {
        Set<String> pairs = new HashSet<>();
        for (NearbyLocality n : nearbyRepository.findByCityIgnoreCase(city)) {
            pairs.add(MatchingService.key(n.getLocality(), n.getNearbyLocality()));
            pairs.add(MatchingService.key(n.getNearbyLocality(), n.getLocality()));
        }
        return pairs;
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}