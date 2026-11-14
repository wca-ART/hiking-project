package com.hiking.afw.statemachine;

import com.hiking.common.BizException;

import java.util.Map;
import java.util.Set;

/**
 * 备案状态机。唯一实现，Service 里只能通过 transition() 改状态。
 * 合法流转见 docs/contracts/enums.md，非法流转一律 409。
 */
public final class FilingStateMachine {

    private static final Map<String, Set<String>> ALLOWED = Map.of(
            "DRAFT", Set.of("SUBMITTED", "AUDITING", "CANCELED"),
            "SUBMITTED", Set.of("AUDITING", "FILED", "DRAFT", "CANCELED"),
            "AUDITING", Set.of("FILED", "DRAFT", "CANCELED"),
            "FILED", Set.of("ONGOING", "CANCELED"),
            "ONGOING", Set.of("DONE", "CANCELED"),
            "DONE", Set.of(),
            "CANCELED", Set.of()
    );

    private FilingStateMachine() {
    }

    public static boolean canTransit(String from, String to) {
        Set<String> targets = ALLOWED.get(from);
        return targets != null && targets.contains(to);
    }

    public static void assertTransit(String from, String to) {
        if (!canTransit(from, to)) {
            throw BizException.conflict("备案状态不能从 " + from + " 变为 " + to);
        }
    }
}