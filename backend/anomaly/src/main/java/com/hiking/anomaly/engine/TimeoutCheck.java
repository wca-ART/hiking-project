package com.hiking.anomaly.engine;

import com.hiking.afw.entity.Filing;
import com.hiking.afw.repository.FilingRepository;
import com.hiking.common.Constants;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 超时未打卡：nextCheckInAt + 宽限期(15min) 已过。
 * 判定用 nextCheckInAt 本身而不是「距上次打卡多久」，这样改打卡间隔也成立。
 */
@Component
public class TimeoutCheck implements AnomalyCheck {

    private final FilingRepository filings;

    public TimeoutCheck(FilingRepository filings) {
        this.filings = filings;
    }

    @Override
    public String type() {
        return "TIMEOUT";
    }

    @Override
    public List<Detected> detect() {
        Instant threshold = Instant.now();
        List<Detected> result = new ArrayList<>();
        for (String status : List.of("ONGOING", "FILED")) {
            for (Filing filing : filings.findByStatusAndNextCheckInAtBefore(status, threshold)) {
                Instant deadline = filing.getNextCheckInAt().plus(Duration.ofMinutes(Constants.CHECK_IN_GRACE_MIN));
                if (deadline.isAfter(threshold)) {
                    continue;
                }
                long overdueMin = Duration.between(deadline, threshold).toMinutes();
                String severity = overdueMin >= Constants.CHECK_IN_ESCALATE_MIN ? "HIGH" : "MEDIUM";
                result.add(new Detected(
                        filing.getId(),
                        filing.getUserId(),
                        severity,
                        "已超过 " + overdueMin + " 分钟未打卡（应打卡时间 " + filing.getNextCheckInAt() + "）"));
            }
        }
        return result;
    }
}