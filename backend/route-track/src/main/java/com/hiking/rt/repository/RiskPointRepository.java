package com.hiking.rt.repository;

import com.hiking.rt.entity.RiskPoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface RiskPointRepository extends JpaRepository<RiskPoint, Long> {

    List<RiskPoint> findByStatusOrderByIdDesc(String status);

    List<RiskPoint> findByRouteIdAndStatus(Long routeId, String status);

    /**
     * 附近的活跃风险点。必须把 geometry 转成 geography，否则 ST_DWithin 的单位是「度」，
     * 1000 会被理解成 1000 度（等于全地球）。
     *
     * 注意（血泪教训）：这里必须写 cast(x as geography)，不能用 PG 的 `x::geography` 简写 ——
     * Spring Data 的 @Query 会把 `::` 吃成命名参数前缀，生成 SQL 变成 `rp.geom:geography`
     * 直接报 `syntax error at or near ":"`。实测踩过一次。
     */
    @Query(value = """
            select rp.* from risk_point rp
            where rp.status = 'ACTIVE'
              and rp.valid_from <= now()
              and rp.valid_to >= now()
              and (:routeId is null or rp.route_id = :routeId)
              and rp.geom is not null
              and ST_DWithin(
                    cast(rp.geom as geography),
                    cast(ST_SetSRID(ST_MakePoint(:lng, :lat), 4326) as geography),
                    :radiusM)
            order by ST_Distance(
                    cast(rp.geom as geography),
                    cast(ST_SetSRID(ST_MakePoint(:lng, :lat), 4326) as geography))
            limit :limit
            """, nativeQuery = true)
    List<RiskPoint> findNearby(@Param("lng") double lng,
                               @Param("lat") double lat,
                               @Param("radiusM") double radiusM,
                               @Param("routeId") Long routeId,
                               @Param("limit") int limit);
}