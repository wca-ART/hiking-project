package com.hiking.common;

/**
 * 业务常量。数值来源 docs/contracts/params.md，改这里必须同步改文档。
 * 所有模块引用本类，禁止各自写魔法数字。
 */
public final class Constants {

    private Constants() {
    }

    // ===== 定期打卡 =====
    /** 默认打卡间隔（分钟） */
    public static final int CHECK_IN_INTERVAL_MIN = 30;
    /** 宽限期（分钟）：应打卡时间 + 15 分钟内不判超时 */
    public static final int CHECK_IN_GRACE_MIN = 15;
    /** 宽限期后再等 30 分钟仍无响应 → 升级通知 */
    public static final int CHECK_IN_ESCALATE_MIN = 30;

    // ===== 偏离判定 =====
    /** 距路线 200m 视为偏离 */
    public static final double DEVIATION_DISTANCE_M = 200d;
    /** 连续 3 个点偏离才判定 */
    public static final int DEVIATION_MIN_POINTS = 3;
    /** 或持续偏离 10 分钟 */
    public static final int DEVIATION_MIN_MINUTES = 10;
    /** 精度差于此值的点不参与判定（米） */
    public static final double GPS_ACCURACY_BAD_M = 100d;

    // ===== 静止判定 =====
    public static final int STILL_MINUTES = 60;
    public static final double STILL_RADIUS_M = 100d;

    // ===== 采集 =====
    public static final int LOCATION_INTERVAL_FAST_S = 60;
    public static final int LOCATION_INTERVAL_SAVER_S = 300;
    public static final int BATTERY_LOW_PCT = 20;
    public static final int TRACK_UPLOAD_BATCH = 20;

    // ===== 地理 =====
    public static final double OFFLINE_GEOFENCE_RADIUS_M = 300d;
    public static final double TRACK_SIMPLIFY_M = 5d;
    public static final int NEARBY_DEFAULT_RADIUS_M = 1000;
    public static final int RISK_POINT_DEFAULT_VALID_DAYS = 30;

    // ===== 安全 =====
    public static final int JWT_ACCESS_TTL_MIN = 120;
    public static final int JWT_REFRESH_TTL_DAYS = 7;
    public static final int PASSWORD_MIN_LEN = 8;
    public static final int USERNAME_MIN_LEN = 4;
    public static final int USERNAME_MAX_LEN = 32;
    public static final int LOGIN_MAX_FAIL = 5;
    public static final int LOGIN_LOCK_MIN = 15;

    // ===== 分页 =====
    public static final int PAGE_DEFAULT_SIZE = 20;
    public static final int PAGE_MAX_SIZE = 100;
}