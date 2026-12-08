package com.szb.agent.admin.common.pojo;

import lombok.Data;
import lombok.RequiredArgsConstructor;

import java.io.Serializable;

@Data
@RequiredArgsConstructor
public class PageParam implements Serializable {

    private static final Integer PAGE_NO = 1;
    private static final Integer PAGE_SIZE = 10;

    /**
     * 不分页参数
     */
    public static final Integer PAGE_SIZE_NONE = -1;

    private Integer pageNo = PAGE_NO;

    private Integer pageSize = PAGE_SIZE;

}
