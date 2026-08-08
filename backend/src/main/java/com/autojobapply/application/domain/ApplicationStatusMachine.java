package com.autojobapply.application.domain;

import java.util.Map;
import java.util.Set;

public final class ApplicationStatusMachine {

    public static final Set<String> ALL = Set.of(
            "SAVED", "READY_TO_APPLY", "USER_REVIEW", "SUBMITTED",
            "REJECTED", "INTERVIEW", "OFFER", "WITHDRAWN"
    );

    private static final Map<String, Set<String>> TRANSITIONS = Map.of(
            "SAVED", Set.of("READY_TO_APPLY", "USER_REVIEW", "WITHDRAWN"),
            "READY_TO_APPLY", Set.of("USER_REVIEW", "WITHDRAWN"),
            "USER_REVIEW", Set.of("SUBMITTED", "READY_TO_APPLY", "WITHDRAWN"),
            "SUBMITTED", Set.of("INTERVIEW", "REJECTED", "OFFER", "WITHDRAWN"),
            "INTERVIEW", Set.of("OFFER", "REJECTED", "WITHDRAWN"),
            "OFFER", Set.of("WITHDRAWN"),
            "REJECTED", Set.of(),
            "WITHDRAWN", Set.of()
    );

    private ApplicationStatusMachine() {
    }

    public static boolean canTransition(String from, String to) {
        if (to == null || !ALL.contains(to)) {
            return false;
        }
        if (from == null) {
            return "SAVED".equals(to);
        }
        if (from.equals(to)) {
            return true;
        }
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    public static boolean requiresExplicitSubmit(String from, String to) {
        return "SUBMITTED".equals(to) && !"SUBMITTED".equals(from);
    }
}
