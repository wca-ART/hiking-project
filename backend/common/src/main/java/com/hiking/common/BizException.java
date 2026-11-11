package com.hiking.common;

import lombok.Getter;

/**
 * 业务异常。由 {@link GlobalExceptionHandler} 统一转成 ApiResult。
 * 抛出它表示「操作不合法」，而不是程序 BUG。
 */
@Getter
public class BizException extends RuntimeException {

    private final int code;

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(String message) {
        this(ErrorCodes.BAD_REQUEST, message);
    }

    public static BizException of(int code, String message) {
        return new BizException(code, message);
    }

    public static BizException notFound(String message) {
        return new BizException(ErrorCodes.NOT_FOUND, message);
    }

    public static BizException conflict(String message) {
        return new BizException(ErrorCodes.CONFLICT, message);
    }

    public static BizException forbidden(String message) {
        return new BizException(ErrorCodes.FORBIDDEN, message);
    }
}