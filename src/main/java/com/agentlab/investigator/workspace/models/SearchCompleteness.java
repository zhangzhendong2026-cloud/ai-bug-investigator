package com.agentlab.investigator.workspace.models;

public enum SearchCompleteness {

    // 所有发现的文件均已成功检查
    COMPLETE,

    // 有文件被跳过或读取失败
    PARTIAL,

    // 目录下文件太多，没有读完内容。看 directories 里的路径再搜
    TRUNCATED
}
