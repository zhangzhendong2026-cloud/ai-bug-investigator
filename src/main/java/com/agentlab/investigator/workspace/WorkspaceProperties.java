package com.agentlab.investigator.workspace;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.LinkedHashSet;
import java.util.Set;

@Data
@Configuration
@ConfigurationProperties(prefix = "agent.workspace")
public class WorkspaceProperties {
    private String id;
    private String name;
    private String rootPath;
    private boolean readOnly;

    /** 单次列出文件的最大条数 */
    private int maxFiles = 200;

    /** 单个文件最多返回的命中行数，超出部分只计数不返回 */
    private int maxHitsPerFile = 20;

    /** 遍历时直接跳过、不进入的目录名 */
    private Set<String> excludedDirs = new LinkedHashSet<>();

    /** 允许读取的文件扩展名，含前导点 */
    private Set<String> allowedExtensions = new LinkedHashSet<>();

    /** 敏感文件名，命中后禁止读取 */
    private Set<String> sensitiveFiles = new LinkedHashSet<>();

    /** 敏感目录名，命中后其下文件禁止读取 */
    private Set<String> sensitiveDirs = new LinkedHashSet<>();
}
