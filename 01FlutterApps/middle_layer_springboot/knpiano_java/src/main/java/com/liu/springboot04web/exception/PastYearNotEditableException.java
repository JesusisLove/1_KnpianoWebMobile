package com.liu.springboot04web.exception;

// 子科目：过去年度（小于当前年度）的记录不能新增、修改、删除
public class PastYearNotEditableException extends RuntimeException {

    public PastYearNotEditableException(int year) {
        super(year + "年是过去年度，不能新增、修改或删除");
    }
}
