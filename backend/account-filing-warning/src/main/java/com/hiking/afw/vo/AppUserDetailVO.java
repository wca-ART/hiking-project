package com.hiking.afw.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/** 管理端用户详情：账号信息 + 该用户全部报备。 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AppUserDetailVO extends AppUserVO {

    /** 完整手机号：仅超管可见（救援联络用）；副管理员为 null，前端回退 phoneMasked */
    private String phone;

    /** 完整身份证号：仅超管可见；副管理员为 null，前端回退 idCardMasked */
    private String idCard;

    /** 该用户最近 100 条报备 */
    private List<FilingVO> filings;

    private long filingTotal;
}