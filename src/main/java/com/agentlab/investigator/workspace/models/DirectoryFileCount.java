package com.agentlab.investigator.workspace.models;

/**
 * 某个目录下还有多少可搜索文件。
 * 搜索范围超过上限时返回它，调用方再用这个 path 缩小范围重搜。
 */
public record DirectoryFileCount(
        String path,
        int fileCount
) {
}
