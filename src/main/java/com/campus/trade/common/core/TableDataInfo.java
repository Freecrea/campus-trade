package com.campus.trade.common.core;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;

/**
 * 分页响应结构（沿用若依约定：total / rows）
 */
public class TableDataInfo {

    private int code;
    private String msg;
    private long total;
    private List<?> rows;

    public static TableDataInfo build(IPage<?> page) {
        TableDataInfo info = new TableDataInfo();
        info.setCode(200);
        info.setMsg("查询成功");
        info.setTotal(page.getTotal());
        info.setRows(page.getRecords());
        return info;
    }

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public long getTotal() {
        return total;
    }

    public void setTotal(long total) {
        this.total = total;
    }

    public List<?> getRows() {
        return rows;
    }

    public void setRows(List<?> rows) {
        this.rows = rows;
    }
}
