package com.hiking.afw.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.util.List;

/**
 * 我的信息 / 管理员账号信息。
 * 默认只给掩码；完整手机号、身份证号、紧急联系人电话仅在「超管查看管理员列表」时填充，
 * 其他场景（/me）保持为 null 且不参与序列化。
 */
@Data
public class MeVO {

    private Long userId;
    private String username;
    private String nickname;
    private String realName;
    /** 形如 138****8000 */
    private String phoneMasked;
    /** 形如 330***********1234；未填实名证件时为 null */
    private String idCardMasked;
    private String privacyScope;
    private String role;
    /** 初始管理员（可以添加其他管理员） */
    private boolean superAdmin;
    /** 兼容旧字段：第一个紧急联系人的姓名/电话 */
    private String emergencyContactName;
    private String emergencyContactPhone;
    /** R2：多个紧急联系人 */
    private List<ContactVO> contacts;

    /** 完整手机号：仅超管查看管理员列表时填充 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String phone;

    /** 完整身份证号：仅超管查看管理员列表时填充 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String idCard;

    /** 完整紧急联系人手机号：仅超管查看管理员列表时填充（与 emergencyContactPhone 掩码区分） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String emergencyContactPhoneFull;
}