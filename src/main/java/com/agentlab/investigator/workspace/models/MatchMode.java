package com.agentlab.investigator.workspace.models;

public enum MatchMode {

    // 大小写不敏感的纯子串匹配（默认）
    LITERAL,

    // 子串匹配，但关键字前后不能紧跟标识符字符（字母、数字、下划线、$）
    WHOLE_WORD,

    // 关键字按 Java 正则语法编译，大小写不敏感
    REGEX
}
