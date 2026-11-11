package com.hiking.afw.config;

import com.hiking.afw.entity.AppUser;
import com.hiking.afw.repository.AppUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 启动时确保存在一个管理员账号（表里没有 ADMIN 才建）。
 * 初始密码来自配置 hiking.admin.password，第一次登录后必须改密。
 */
@Component
public class AdminInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminInitializer.class);

    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final String username;
    private final String password;

    public AdminInitializer(AppUserRepository users,
                            PasswordEncoder encoder,
                            @Value("${hiking.admin.username:admin}") String username,
                            @Value("${hiking.admin.password:Admin@123456}") String password) {
        this.users = users;
        this.encoder = encoder;
        this.username = username;
        this.password = password;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (users.countByRole("ADMIN") > 0) {
            return;
        }
        AppUser admin = new AppUser();
        admin.setUsername(username);
        admin.setPasswordHash(encoder.encode(password));
        admin.setRole("ADMIN");
        admin.setRealName("系统管理员");
        admin.setPhone("13800000000");
        admin.setPrivacyScope("ADMIN");
        admin.setEnabled(Boolean.TRUE);
        users.save(admin);
        log.warn("已创建初始管理员账号 {}，请登录后立即修改密码", username);
    }
}