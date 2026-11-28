package com.agentlab.investigator.workspace;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/workspace")
public class WorkspaceController {
    private final WorkspaceService workspaceService;
    public WorkspaceController(WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }
    @GetMapping("/health")
    public Map<String, Boolean> isValid() {
        Map<String, Boolean> result = Map.of("isValid", workspaceService.isValid());
        return result;
    }

    /**
     * 列出工作区内指定目录下的文件。
     *
     * @param path 相对工作区根目录的目录，默认为根目录；不允许绝对路径或越出根目录
     * @return 相对工作区根目录的文件路径，分隔符统一为 "/"，最多 200 条
     */
    @GetMapping("/files")
    public List<String> listFiles(@RequestParam(defaultValue = ".") String path) {
        return workspaceService.listProjectFiles(path);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleIllegalArgument(IllegalArgumentException e) {
        return Map.of("error", String.valueOf(e.getMessage()));
    }

    @ExceptionHandler(SecurityException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public Map<String, String> handleSecurity(SecurityException e) {
        return Map.of("error", String.valueOf(e.getMessage()));
    }
}
