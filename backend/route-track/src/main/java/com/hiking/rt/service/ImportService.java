package com.hiking.rt.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hiking.common.BizException;
import com.hiking.common.ErrorCodes;
import com.hiking.common.audit.Auditable;
import com.hiking.rt.entity.RiskPoint;
import com.hiking.rt.entity.RouteLine;
import com.hiking.rt.geo.GeoJson;
import com.hiking.rt.repository.RiskPointRepository;
import com.hiking.rt.repository.RouteLineRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * R7 批量导入：GeoJSON / GPX。
 *
 * 逐条处理、逐条报错：某一条坐标非法只把它记进 errors，不影响其他条目入库；
 * 返回 {created, skipped, errors:[{index, message}]}，前端能把失败原因直接展示给操作员。
 */
@Service
public class ImportService {

    private final RiskPointRepository riskPoints;
    private final RouteLineRepository routes;
    private final ObjectMapper mapper = new ObjectMapper();

    public ImportService(RiskPointRepository riskPoints, RouteLineRepository routes) {
        this.riskPoints = riskPoints;
        this.routes = routes;
    }

    /** 导入风险点：支持 GeoJSON FeatureCollection(Point) 与 GPX <wpt>。 */
    @Transactional
    @Auditable(action = "RISK_POINT_IMPORT", targetType = "RISK_POINT")
    public ImportResult importRiskPoints(String raw, Long routeId, String defaultType, String defaultLevel) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "请提供 GeoJSON 或 GPX 内容");
        }
        ImportResult result = new ImportResult();
        List<RawPoint> rawPoints = new ArrayList<>();
        if (isXml(raw)) {
            rawPoints.addAll(parseGpxWaypoints(raw, result));
        } else {
            rawPoints.addAll(parseGeoJsonPoints(raw, result));
        }
        Instant now = Instant.now();
        int index = 0;
        for (RawPoint p : rawPoints) {
            index++;
            try {
                if (!validCoordinate(p.lng, p.lat)) {
                    throw new IllegalArgumentException("坐标超出中国范围，可能是经纬度写反");
                }
                RiskPoint point = new RiskPoint();
                point.setRouteId(routeId);
                point.setType(p.type == null || p.type.isBlank()
                        ? (defaultType == null ? "OTHER" : defaultType) : p.type);
                point.setLevel(p.level == null || p.level.isBlank()
                        ? (defaultLevel == null ? "MEDIUM" : defaultLevel) : p.level);
                point.setGeom(GeoJson.point(p.lng, p.lat));
                point.setDescription(p.description);
                point.setSource("IMPORT");
                point.setStatus("ACTIVE");
                point.setValidFrom(now);
                point.setValidTo(now.plus(Duration.ofDays(30)));
                riskPoints.save(point);
                result.created++;
            } catch (Exception e) {
                result.addError(index, e.getMessage());
            }
        }
        return result;
    }

    /** 导入路线：GeoJSON LineString 或多段 LineString 合并成一条；GPX 取第一条 <trkseg>。 */
    @Transactional
    @Auditable(action = "ROUTE_IMPORT", targetType = "ROUTE")
    public ImportResult importRoute(String raw, String name, String difficulty, String description) {
        if (raw == null || raw.isBlank()) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "请提供 GeoJSON 或 GPX 内容");
        }
        ImportResult result = new ImportResult();
        List<List<Double>> line;
        if (isXml(raw)) {
            line = parseGpxTrack(raw);
        } else {
            line = parseGeoJsonLine(raw);
        }
        if (line.size() < 2) {
            result.addError(1, "轨迹点少于 2 个，无法生成路线");
            return result;
        }
        try {
            for (List<Double> pair : line) {
                if (!validCoordinate(pair.get(0), pair.get(1))) {
                    throw new IllegalArgumentException("坐标超出中国范围，可能是经纬度写反");
                }
            }
            RouteLine route = new RouteLine();
            route.setName(name == null || name.isBlank() ? "导入路线 " + Instant.now().toString() : name);
            route.setDifficulty(difficulty == null || difficulty.isBlank() ? "MEDIUM" : difficulty);
            route.setDescription(description);
            route.setGeom(GeoJson.lineString(line));
            route.setDistanceM(BigDecimal.valueOf(GeoJson.lengthMeters(line))
                    .setScale(2, RoundingMode.HALF_UP));
            route.setStatus("ACTIVE");
            routes.save(route);
            result.created = 1;
        } catch (Exception e) {
            result.addError(1, e.getMessage());
        }
        return result;
    }

    // ============================ 解析 ============================

    private List<RawPoint> parseGeoJsonPoints(String raw, ImportResult result) {
        List<RawPoint> list = new ArrayList<>();
        JsonNode root;
        try {
            root = mapper.readTree(raw);
        } catch (Exception e) {
            result.addError(1, "GeoJSON 解析失败：" + e.getMessage());
            return list;
        }
        if ("FeatureCollection".equals(root.path("type").asText())) {
            JsonNode features = root.path("features");
            for (JsonNode feature : features) {
                extractPoint(feature, list);
            }
        } else if ("Feature".equals(root.path("type").asText())) {
            extractPoint(root, list);
        } else if (root.path("coordinates").isArray()) {
            JsonNode c = root.path("coordinates");
            list.add(new RawPoint(c.get(0).asDouble(), c.get(1).asDouble(), null, null, null));
        } else {
            result.addError(1, "只支持 GeoJSON FeatureCollection / Feature / Point");
        }
        return list;
    }

    private void extractPoint(JsonNode feature, List<RawPoint> list) {
        JsonNode geometry = feature.path("geometry");
        JsonNode coordinates = geometry.path("coordinates");
        if (!coordinates.isArray() || coordinates.size() < 2) {
            return;
        }
        JsonNode props = feature.path("properties");
        list.add(new RawPoint(
                coordinates.get(0).asDouble(),
                coordinates.get(1).asDouble(),
                text(props, "type"),
                text(props, "level"),
                text(props, "description")));
    }

    private List<RawPoint> parseGpxWaypoints(String raw, ImportResult result) {
        List<RawPoint> list = new ArrayList<>();
        try {
            Document doc = parseXml(raw);
            NodeList nodes = doc.getElementsByTagName("wpt");
            for (int i = 0; i < nodes.getLength(); i++) {
                Element e = (Element) nodes.item(i);
                list.add(new RawPoint(
                        Double.parseDouble(e.getAttribute("lon")),
                        Double.parseDouble(e.getAttribute("lat")),
                        childText(e, "type"),
                        childText(e, "sym"),
                        childText(e, "desc")));
            }
        } catch (Exception e) {
            result.addError(1, "GPX 解析失败：" + e.getMessage());
        }
        return list;
    }

    private List<List<Double>> parseGeoJsonLine(String raw) {
        try {
            JsonNode root = mapper.readTree(raw);
            JsonNode coords = "FeatureCollection".equals(root.path("type").asText())
                    ? root.path("features").get(0).path("geometry").path("coordinates")
                    : root.has("geometry") ? root.path("geometry").path("coordinates") : root.path("coordinates");
            List<List<Double>> line = new ArrayList<>();
            flatten(coords, line);
            return line;
        } catch (Exception e) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "GeoJSON 解析失败：" + e.getMessage());
        }
    }

    private void flatten(JsonNode node, List<List<Double>> out) {
        if (node == null || node.isMissingNode()) {
            return;
        }
        if (node.isArray() && node.size() >= 2 && node.get(0).isNumber() && node.get(1).isNumber()) {
            out.add(List.of(node.get(0).asDouble(), node.get(1).asDouble()));
            return;
        }
        if (node.isArray()) {
            for (JsonNode child : node) {
                flatten(child, out);
            }
        }
    }

    private List<List<Double>> parseGpxTrack(String raw) {
        List<List<Double>> line = new ArrayList<>();
        try {
            Document doc = parseXml(raw);
            NodeList nodes = doc.getElementsByTagName("trkpt");
            for (int i = 0; i < nodes.getLength(); i++) {
                Element e = (Element) nodes.item(i);
                line.add(List.of(Double.parseDouble(e.getAttribute("lon")),
                        Double.parseDouble(e.getAttribute("lat"))));
            }
        } catch (Exception e) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "GPX 解析失败：" + e.getMessage());
        }
        return line;
    }

    private Document parseXml(String raw) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        // 导入文件来自外部，关掉外部实体解析，避免 XXE
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setExpandEntityReferences(false);
        return factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(raw.getBytes(StandardCharsets.UTF_8)));
    }

    private String childText(Element parent, String tag) {
        NodeList list = parent.getElementsByTagName(tag);
        if (list.getLength() == 0) {
            return null;
        }
        return list.item(0).getTextContent();
    }

    private String text(JsonNode props, String key) {
        JsonNode node = props.path(key);
        return node.isMissingNode() || node.isNull() ? null : node.asText();
    }

    private boolean isXml(String raw) {
        return raw.trim().startsWith("<");
    }

    private boolean validCoordinate(double lng, double lat) {
        return lng >= 73 && lng <= 136 && lat >= 3 && lat <= 54;
    }

    // ============================ 结构 ============================

    private record RawPoint(double lng, double lat, String type, String level, String description) {
    }

    /** 导入结果：成功条数 + 逐条错误。 */
    public static class ImportResult {
        public int created;
        public int skipped;
        public final List<ItemError> errors = new ArrayList<>();

        public void addError(int index, String message) {
            errors.add(new ItemError(index, message == null ? "未知错误" : message));
        }

        public List<ItemError> getErrors() {
            return errors;
        }

        public int getCreated() {
            return created;
        }

        public int getSkipped() {
            return skipped;
        }
    }

    public record ItemError(int index, String message) {
    }
}