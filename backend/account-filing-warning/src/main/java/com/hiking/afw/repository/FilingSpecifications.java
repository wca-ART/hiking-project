package com.hiking.afw.repository;

import com.hiking.afw.entity.AppUser;
import com.hiking.afw.entity.Filing;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 管理端备案检索的条件拼装（A 域）。
 *
 * 为什么用 Specification 而不是一条 @Query 里写 `(:x is null or ...)`：
 * Hibernate 6 对「只出现在 is null 判断里」的参数推不出类型，
 * 会把 keyword 按 bytea 绑定，PostgreSQL 直接报
 * `operator does not exist: character varying ~~ bytea`；
 * 加上 cast 之后又变成 `could not determine data type of parameter $5`。
 * 用 Criteria API 逐条拼条件，参数类型由实体属性决定，不会再踩这两个坑。
 *
 * keyword 覆盖回执号、备注、以及提交人用户名 / 实名 / 昵称 / 手机号（R16）。
 */
public final class FilingSpecifications {

    private FilingSpecifications() {
    }

    public static Specification<Filing> of(String status, Long routeId, Instant from, Instant to, String keyword) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null && !status.isBlank()) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (routeId != null) {
                predicates.add(cb.equal(root.get("routeId"), routeId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("planEndAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("planStartAt"), to));
            }
            if (keyword != null && !keyword.isBlank()) {
                String like = "%" + keyword.toLowerCase(Locale.ROOT) + "%";
                Subquery<Long> userSub = query.subquery(Long.class);
                Root<AppUser> user = userSub.from(AppUser.class);
                userSub.select(user.get("id")).where(cb.or(
                        cb.like(cb.lower(user.get("username")), like),
                        cb.like(cb.lower(user.get("realName")), like),
                        cb.like(cb.lower(user.get("nickname")), like),
                        cb.like(cb.lower(user.get("phone")), like)
                ));
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("remark")), like),
                        cb.like(cb.lower(root.get("receiptNo")), like),
                        root.get("userId").in(userSub)
                ));
            }
            // 没有任何条件时 cb.and() 返回恒真，等价于全表分页
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}