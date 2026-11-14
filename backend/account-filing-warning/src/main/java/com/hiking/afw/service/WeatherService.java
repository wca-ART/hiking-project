package com.hiking.afw.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiking.afw.dto.WarningPublishRequest;
import com.hiking.afw.entity.Warning;
import com.hiking.afw.repository.WarningRepository;
import com.hiking.afw.vo.WarningVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 天气预警源（R21）。
 *
 * 约定：数据源返回 JSON，形如
 * {"alerts":[{"routeId":4,"level":"HIGH","title":"暴雨橙色预警","content":"...","validTo":"2026-11-12T12:00:00Z"}]}
 * 命中后不直接推送，先落 PENDING_CONFIRM，由管理员在 Web「预警管理」确认后再触达出行者，
 * 避免误报。数据源地址由 hiking.weather.endpoint 配置；未配置时定时任务直接跳过。
 *
 * 另外提供 ingest(json) 供管理端手工推送报文，便于没有外网时演练与验收。
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    private final WarningRepository warnings;
    private final WarningService warningService;
    private final ObjectMapper mapper = new ObjectMapper();
    private final String endpoint;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public WeatherService(WarningRepository warnings,
                          WarningService warningService,
                          @Value("${hiking.weather.endpoint:}") String endpoint) {
        this.warnings = warnings;
        this.warningService = warningService;
        this.endpoint = endpoint;
    }

    @Scheduled(initialDelayString = "${hiking.weather.initial-delay-ms:60000}",
            fixedDelayString = "${hiking.weather.scan-ms:600000}")
    public void scheduledScan() {
        if (endpoint == null || endpoint.isBlank()) {
            return;
        }
        try {
            HttpResponse<String> res = http.send(
                    HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(10)).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) {
                log.warn("天气预警源返回 {}，本轮跳过", res.statusCode());
                return;
            }
            int created = ingest(res.body());
            log.info("天气预警源解析完成，新增待确认预警 {} 条", created);
        } catch (Exception e) {
            log.warn("拉取天气预警失败：{}", e.getMessage());
        }
    }

    /** 解析并落 PENDING_CONFIRM，返回新建条数。重复标题且未过期的直接跳过。 */
    public int ingest(String json) throws Exception {
        JsonNode root = mapper.readTree(json);
        JsonNode alerts = root.path("alerts");
        if (!alerts.isArray()) {
            return 0;
        }
        int created = 0;
        for (JsonNode alert : alerts) {
            String title = alert.path("title").asText(null);
            if (title == null || title.isBlank()) {
                continue;
            }
            if (isDuplicate(title)) {
                continue;
            }
            WarningPublishRequest req = new WarningPublishRequest();
            req.setType(alert.path("type").asText("WEATHER"));
            req.setLevel(alert.path("level").asText("MEDIUM"));
            req.setTitle(title);
            req.setContent(alert.path("content").asText(""));
            if (alert.hasNonNull("routeId")) {
                req.setRouteId(alert.get("routeId").asLong());
            }
            if (alert.hasNonNull("validTo")) {
                req.setValidTo(Instant.parse(alert.get("validTo").asText()));
            }
            if (alert.hasNonNull("validFrom")) {
                req.setValidFrom(Instant.parse(alert.get("validFrom").asText()));
            }
            warningService.createPendingWeather(null, req);
            created++;
        }
        return created;
    }

    /** 同标题且仍在待确认/已发布的，视为重复告警，不重复建。 */
    private boolean isDuplicate(String title) {
        return warnings.existsByTitleAndStatusIn(title, List.of("PENDING_CONFIRM", "PUBLISHED"));
    }

    /** 管理端手工确认后触达；供报表与演练使用。 */
    public List<WarningVO> pendingList() {
        List<WarningVO> result = new ArrayList<>();
        for (Warning w : warnings.findByStatusOrderByCreatedAtDesc("PENDING_CONFIRM")) {
            WarningVO vo = new WarningVO();
            vo.setId(w.getId());
            vo.setType(w.getType());
            vo.setLevel(w.getLevel());
            vo.setTitle(w.getTitle());
            vo.setContent(w.getContent());
            vo.setStatus(w.getStatus());
            vo.setRouteId(w.getRouteId());
            vo.setSource(w.getSource());
            vo.setValidFrom(w.getValidFrom());
            vo.setValidTo(w.getValidTo());
            result.add(vo);
        }
        return result;
    }
}