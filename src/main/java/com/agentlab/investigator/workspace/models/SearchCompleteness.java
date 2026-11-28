package com.agentlab.investigator.workspace.models;

public enum SearchCompleteness {

    // 所有发现的文件均已成功检查
    COMPLETE,

    // 有文件被跳过或读取失败
    PARTIAL,

    // 文件数量达到上限，扫描提前结束
    TRUNCATED
}
