package com.hiking.afw.repository;

import com.hiking.afw.entity.AppUser;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    java.util.List<AppUser> findByRole(String role);

    /** 管理端用户人员管理：按角色分页。 */
    Page<AppUser> findByRole(String role, Pageable pageable);

    /** 管理端用户人员管理：用户名 / 昵称 / 实名 / 手机号模糊搜索（keyword 需已小写并带 %）。 */
    @Query("""
            select u from AppUser u
            where u.role = 'USER'
              and (lower(u.username) like :kw
                   or lower(coalesce(u.realName, '')) like :kw
                   or lower(coalesce(u.nickname, '')) like :kw
                   or coalesce(u.phone, '') like :kw)
            """)
    Page<AppUser> searchUsers(@Param("kw") String kw, Pageable pageable);

    Optional<AppUser> findByUsername(String username);

    boolean existsByUsername(String username);

    long countByRole(String role);
}