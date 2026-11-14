package com.hiking.common;

/**
 * 错误码表。规则：HTTP 状态码 + 两位业务位。
 * 前端按 code 判断，不要用 message 做逻辑。
 */
public final class ErrorCodes {

    private ErrorCodes() {
    }

    /** 成功 */
    public static final int OK = 0;

    /** 参数错误 / 业务校验失败 */
    public static final int BAD_REQUEST = 40000;
    /** 未登录或 token 失效 */
    public static final int UNAUTHORIZED = 40100;
    /** 无权限（角色不够、不是本人数据） */
    public static final int FORBIDDEN = 40300;
    /** 资源不存在 */
    public static final int NOT_FOUND = 40400;
    /** 状态流转非法、重复提交 */
    public static final int CONFLICT = 40900;
    /** 服务端异常 */
    public static final int INTERNAL = 50000;
}