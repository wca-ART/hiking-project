package com.hiking.rt.geo;

import com.hiking.common.BizException;
import com.hiking.common.ErrorCodes;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LineString;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 坐标工具。约定：接口里一律 [lng, lat]，数据库里 WGS-84。
 * 前端如果拿的是 GCJ-02（高德/腾讯），必须先转 WGS-84 再进来。
 */
public final class GeoJson {

    private static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    private static final double EARTH_RADIUS_M = 6371008.8;

    private GeoJson() {
    }

    public static Point point(double lng, double lat) {
        checkRange(lng, lat);
        return FACTORY.createPoint(new Coordinate(lng, lat));
    }

    public static LineString lineString(List<List<Double>> pairs) {
        if (pairs == null || pairs.size() < 2) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "至少需要 2 个坐标点");
        }
        List<Coordinate> coordinates = new ArrayList<>();
        for (List<Double> pair : pairs) {
            if (pair == null || pair.size() < 2) {
                continue;
            }
            double lng = pair.get(0);
            double lat = pair.get(1);
            checkRange(lng, lat);
            coordinates.add(new Coordinate(lng, lat));
        }
        if (coordinates.size() < 2) {
            throw new BizException(ErrorCodes.BAD_REQUEST, "至少需要 2 个有效坐标点");
        }
        return FACTORY.createLineString(coordinates.toArray(new Coordinate[0]));
    }

    /** LineString → [[lng,lat], ...]，给前端画线用。 */
    public static List<List<Double>> toPairs(LineString line) {
        List<List<Double>> result = new ArrayList<>();
        if (line == null) {
            return result;
        }
        for (Coordinate c : line.getCoordinates()) {
            result.add(List.of(round6(c.x), round6(c.y)));
        }
        return result;
    }

    /** 两个经纬度点的球面距离（米），用于长度统计与偏离判定。 */
    public static double distanceMeters(double lng1, double lat1, double lng2, double lat2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_M * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    public static double lengthMeters(List<List<Double>> pairs) {
        double sum = 0;
        for (int i = 1; i < pairs.size(); i++) {
            sum += distanceMeters(pairs.get(i - 1).get(0), pairs.get(i - 1).get(1),
                    pairs.get(i).get(0), pairs.get(i).get(1));
        }
        return sum;
    }

    private static void checkRange(double lng, double lat) {
        if (Double.isNaN(lng) || Double.isNaN(lat) || lng < -180 || lng > 180 || lat < -90 || lat > 90) {
            throw new BizException(ErrorCodes.BAD_REQUEST,
                    "坐标不合法：" + lng + "," + lat + "（注意顺序是 经度,纬度）");
        }
    }

    private static double round6(double value) {
        return Math.round(value * 1_000_000d) / 1_000_000d;
    }
}