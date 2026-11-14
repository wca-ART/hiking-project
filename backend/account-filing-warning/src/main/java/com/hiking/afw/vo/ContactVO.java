package com.hiking.afw.vo;

import com.hiking.afw.entity.EmergencyContact;
import lombok.Data;

@Data
public class ContactVO {

    private Long id;
    private String name;
    private String phone;
    private String relation;

    public static ContactVO of(EmergencyContact c) {
        ContactVO vo = new ContactVO();
        vo.setId(c.getId());
        vo.setName(c.getName());
        vo.setPhone(c.getPhone());
        vo.setRelation(c.getRelation());
        return vo;
    }
}
