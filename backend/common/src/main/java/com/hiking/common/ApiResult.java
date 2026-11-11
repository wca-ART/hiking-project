package com.hiking.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一响应体。所有接口（含异常）都返回这个结构。
 * code = 0 表示成功，其余见 {@link ErrorCodes}。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApiResult<T> {

    private int code;
    private String message;
    private T data;
    private String traceId;

    public static <T> ApiResult<T> ok(T data) {
        return ApiResult.<T>builder()
                .code(0)
                .message("ok")
                .data(data)
                .traceId(TraceIdHolder.current())
                .build();
    }

    public static ApiResult<Void> ok() {
        return ok(null);
    }

    public static <T> ApiResult<T> fail(int code, String message) {
        return ApiResult.<T>builder()
                .code(code)
                .message(message)
                .data(null)
                .traceId(TraceIdHolder.current())
                .build();
    }
}