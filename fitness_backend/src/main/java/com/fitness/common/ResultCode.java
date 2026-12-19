package com.fitness.common;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 错误码枚举（与架构设计说明书 2.3 节一致）
 */
@Getter
@AllArgsConstructor
public enum ResultCode {
    SUCCESS(200, "success"),
    PARAM_ERROR(400, "参数错误"),
    UNAUTHORIZED(401, "未登录或登录已过期"),
    FORBIDDEN(403, "无权限执行此操作"),
    NOT_FOUND(404, "资源不存在"),
    CONFLICT(409, "业务状态冲突"),
    SERVER_ERROR(500, "服务器内部错误"),
    AI_SERVICE_ERROR(502, "智能服务暂时不可用，其他功能不受影响"),
    // 业务细分
    USERNAME_OR_PASSWORD_ERROR(1001, "用户名或密码错误"),
    USER_DISABLED(1002, "账号未被启用，请联系管理员"),
    AUDIT_NOT_PASSED(1003, "康复师账号审核未通过，暂不能登录"),
    NEED_CHANGE_PASSWORD(1004, "首次登录请先修改密码");

    private final Integer code;
    private final String message;
}
