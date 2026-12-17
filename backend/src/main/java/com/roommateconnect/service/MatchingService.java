package com.roommateconnect.service;

import com.roommateconnect.dto.MatchResult;
import com.roommateconnect.dto.MatchResult.Component;
import com.roommateconnect.entity.AccommodationType;
import com.roommateconnect.entity.LifestyleOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class MatchingService {

    private final double weightBudget;
    private final double weightLocation;
    private final double weightMoveIn;
    private final double weightAccommodation;
    private final double weightLifestyle;

    public MatchingService() {
        this(0.30, 0.25, 0.15, 0.15, 0.15);
    }

    @Autowired
    public MatchingService(@Value("${app.matching.weight-budget:0.30}") double weightBudget,
                           @Value("${app.matching.weight-location:0.25}") double weightLocation,
                           @Value("${app.matching.weight-move-in:0.15}") double weightMoveIn,
                           @Value("${app.matching.weight-accommodation:0.15}") double weightAccommodation,
                           @Value("${app.matching.weight-lifestyle:0.15}") double weightLifestyle) {
        double sum = weightBudget + weightLocation + weightMoveIn + weightAccommodation + weightLifestyle;
        if (Math.abs(sum - 1.0) > 0.0001) {
            throw new IllegalStateException("Matching weights must add up to 1.0 (now " + sum + ")");
        }
        this.weightBudget = weightBudget;
        this.weightLocation = weightLocation;
        this.weightMoveIn = weightMoveIn;
        this.weightAccommodation = weightAccommodation;
        this.weightLifestyle = weightLifestyle;
    }

    private record Part(double score, String reason) {
    }

    public MatchResult calculate(MatchProfile a, MatchProfile b, Set<String> nearbyLocalities) {
        Part budget = budget(a, b);
        Part location = location(a, b, nearbyLocalities);
        Part moveIn = moveIn(a, b);
        Part accommodation = accommodation(a, b);
        Part lifestyle = lifestyle(a, b);

        double total = budget.score() * weightBudget
                + location.score() * weightLocation
                + moveIn.score() * weightMoveIn
                + accommodation.score() * weightAccommodation
                + lifestyle.score() * weightLifestyle;
        total = round1(total);

        List<Component> components = List.of(
                component("Budget", weightBudget, budget),
                component("Location", weightLocation, location),
                component("Move-in date", weightMoveIn, moveIn),
                component("Accommodation", weightAccommodation, accommodation),
                component("Lifestyle", weightLifestyle, lifestyle));

        return new MatchResult(total, MatchResult.categoryFor(total), components);
    }

    public static String key(String a, String b) {
        return normalize(a) + "|" + normalize(b);
    }

    private Part budget(MatchProfile a, MatchProfile b) {
        if (a.budgetMin() == null || a.budgetMax() == null || b.budgetMin() == null || b.budgetMax() == null) {
            return new Part(0, "Budget not specified");
        }

        BigDecimal low = a.budgetMin().max(b.budgetMin());
        BigDecimal high = a.budgetMax().min(b.budgetMax());
        if (low.compareTo(high) > 0) {
            return new Part(0, "Budgets do not overlap (Rs " + plain(a.budgetMin()) + "-" + plain(a.budgetMax())
                    + " and Rs " + plain(b.budgetMin()) + "-" + plain(b.budgetMax()) + ")");
        }

        BigDecimal widthA = a.budgetMax().subtract(a.budgetMin());
        BigDecimal widthB = b.budgetMax().subtract(b.budgetMin());
        BigDecimal narrower = widthA.min(widthB);

        if (narrower.signum() == 0) {
            return new Part(100, "One budget is a single price that fits inside the other range");
        }

        double ratio = high.subtract(low).doubleValue() / narrower.doubleValue();
        double score = Math.min(100.0, ratio * 100.0);
        return new Part(score, "Budgets share Rs " + plain(low) + "-" + plain(high)
                + " (" + Math.round(score) + "% of the narrower range)");
    }

    private Part location(MatchProfile a, MatchProfile b, Set<String> nearby) {
        if (!same(a.city(), b.city())) {
            return new Part(0, "Different cities (" + show(a.city()) + " and " + show(b.city()) + ")");
        }
        if (same(a.locality(), b.locality())) {
            return new Part(100, "Same locality (" + b.locality() + ")");
        }
        if (a.locality() != null && b.locality() != null && nearby.contains(key(a.locality(), b.locality()))) {
            return new Part(75, "Nearby localities (" + a.locality() + " and " + b.locality() + ")");
        }
        return new Part(40, "Same city (" + a.city() + ") but different or unspecified localities");
    }

    private Part moveIn(MatchProfile a, MatchProfile b) {
        if (a.moveInDate() == null || b.moveInDate() == null) {
            return new Part(50, "Move-in date not specified");
        }
        long days = Math.abs(ChronoUnit.DAYS.between(a.moveInDate(), b.moveInDate()));
        double score;
        if (days == 0) {
            score = 100;
        } else if (days <= 7) {
            score = 85;
        } else if (days <= 15) {
            score = 65;
        } else if (days <= 30) {
            score = 40;
        } else if (days <= 60) {
            score = 20;
        } else {
            score = 0;
        }
        return new Part(score, days == 0 ? "Same move-in date" : "Move-in dates are " + days + " day(s) apart");
    }

    private Part accommodation(MatchProfile a, MatchProfile b) {
        AccommodationType x = a.accommodationType();
        AccommodationType y = b.accommodationType();
        if (x == null || y == null) {
            return new Part(50, "Accommodation type not specified");
        }
        if (x == y) {
            return new Part(100, "Both want " + label(x));
        }
        if (x == AccommodationType.ANY || y == AccommodationType.ANY) {
            return new Part(80, "One of you is open to any accommodation type");
        }
        return new Part(40, "Different accommodation types (" + label(x) + " and " + label(y) + ")");
    }

    private Part lifestyle(MatchProfile a, MatchProfile b) {
        List<String> names = new ArrayList<>();
        List<Double> closeness = new ArrayList<>();

        addScale(names, closeness, "cleanliness", a.cleanliness(), b.cleanliness());
        addScale(names, closeness, "noise level", a.noise(), b.noise());
        addScale(names, closeness, "social style", a.social(), b.social());
        addScale(names, closeness, "smoking", a.smoking(), b.smoking());
        addScale(names, closeness, "sharing", a.sharing(), b.sharing());

        if (a.food() != null && b.food() != null) {
            boolean fits = a.food() == b.food()
                    || a.food() == LifestyleOptions.Food.NO_PREFERENCE
                    || b.food() == LifestyleOptions.Food.NO_PREFERENCE;
            names.add("kitchen rule");
            closeness.add(fits ? 1.0 : 0.0);
        }

        if (names.isEmpty()) {
            return new Part(50, "Not enough lifestyle answers to compare (neutral score)");
        }

        double average = closeness.stream().mapToDouble(Double::doubleValue).average().orElse(0.5);

        List<String> same = new ArrayList<>();
        List<String> different = new ArrayList<>();
        for (int i = 0; i < names.size(); i++) {
            if (closeness.get(i) >= 0.999) {
                same.add(names.get(i));
            } else if (closeness.get(i) < 0.5) {
                different.add(names.get(i));
            }
        }

        StringBuilder reason = new StringBuilder("Compared " + names.size() + " shared answer(s)");
        if (!same.isEmpty()) {
            reason.append(". Same: ").append(String.join(", ", same));
        }
        if (!different.isEmpty()) {
            reason.append(". Different: ").append(String.join(", ", different));
        }
        return new Part(average * 100.0, reason.toString());
    }

    private <E extends Enum<E>> void addScale(List<String> names, List<Double> closeness,
                                              String name, E x, E y) {
        if (x == null || y == null) {
            return;
        }
        int steps = x.getDeclaringClass().getEnumConstants().length;
        double value = steps <= 1 ? 1.0 : 1.0 - (double) Math.abs(x.ordinal() - y.ordinal()) / (steps - 1);
        names.add(name);
        closeness.add(value);
    }

    private Component component(String factor, double weight, Part part) {
        return new Component(factor, (int) Math.round(weight * 100), round1(part.score()), part.reason());
    }

    private static double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private static boolean same(String a, String b) {
        return a != null && b != null && normalize(a).equals(normalize(b));
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }

    private static String show(String value) {
        return value == null || value.isBlank() ? "not set" : value;
    }

    private static String plain(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static String label(AccommodationType type) {
        return type.name().replace('_', ' ').toLowerCase(Locale.ROOT);
    }
}