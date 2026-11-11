package com.hiking.common;

import java.util.UUID;

/**
 * 一次请求的 traceId，写进日志与响应体，排查线上问题时用它串起来。
 */
public final class TraceIdHolder {

    private static final ThreadLocal<String> HOLDER = new ThreadLocal<>();

    private TraceIdHolder() {
    }

    public static String start() {
        String id = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        HOLDER.set(id);
        return id;
    }

    public static String current() {
        String id = HOLDER.get();
        return id == null ? "" : id;
    }

    public static void clear() {
        HOLDER.remove();
    }
}