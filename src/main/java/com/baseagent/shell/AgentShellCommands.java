package com.baseagent.shell;

import com.baseagent.dto.RunResponse;
import com.baseagent.model.RunRecord;
import com.baseagent.model.SystemManifest;
import com.baseagent.service.ExecutionService;
import com.baseagent.service.SystemRegistryService;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.shell.standard.ShellComponent;
import org.springframework.shell.standard.ShellMethod;
import org.springframework.shell.standard.ShellOption;

import java.util.List;
import java.util.Optional;

@ShellComponent
@Slf4j
public class AgentShellCommands {

    private final ExecutionService executionService;
    private final SystemRegistryService systemRegistryService;

    public AgentShellCommands(ExecutionService executionService,
                             SystemRegistryService systemRegistryService) {
        this.executionService = executionService;
        this.systemRegistryService = systemRegistryService;
    }

    @ShellMethod(key = "run", value = "Submit a new task")
    public String run(@ShellOption(help = "The prompt describing the task") String prompt) {
        try {
            // 【修复Optional】使用 Optional 处理系统选择
            Optional<SystemManifest> systemOpt = systemRegistryService.selectSystem(prompt);
            if (systemOpt.isEmpty()) {
                return "Error: No matching system found";
            }
            SystemManifest system = systemOpt.get();

            // Create and execute run
            RunRecord record = executionService.createRun(prompt);
            record = executionService.executeRun(record.getRunId(), system.getId());

            RunResponse response = RunResponse.fromRunRecord(record);

            StringBuilder sb = new StringBuilder();
            sb.append("Task submitted!\n");
            sb.append("  Run ID: ").append(response.getRunId()).append("\n");
            sb.append("  Status: ").append(response.getStatus()).append("\n");
            sb.append("  System: ").append(response.getSelectedSystem()).append("\n");

            if (response.getPendingApprovalId() != null) {
                sb.append("  ⚠️  Requires approval: ").append(response.getPendingApprovalId()).append("\n");
                sb.append("  Use: approve ").append(response.getPendingApprovalId()).append("\n");
            }

            return sb.toString();

        } catch (Exception e) {
            log.error("Run failed", e);
            return "Error: " + e.getMessage();
        }
    }

    @ShellMethod(key = "inspect", value = "Inspect a run status")
    public String inspect(@ShellOption(help = "The run ID") String runId) {
        return executionService.getRun(runId)
                .map(record -> {
                    StringBuilder sb = new StringBuilder();
                    sb.append("Run ID: ").append(record.getRunId()).append("\n");
                    sb.append("Status: ").append(record.getStatus()).append("\n");
                    sb.append("Current Step: ").append(record.getCurrentStep()).append("\n");
                    sb.append("System: ").append(record.getSelectedSystem()).append("\n");
                    if (record.getPendingApprovalId() != null) {
                        sb.append("Pending Approval: ").append(record.getPendingApprovalId()).append("\n");
                    }
                    return sb.toString();
                })
                .orElse("Run not found: " + runId);
    }

    @ShellMethod(key = "approve", value = "Approve a pending run")
    public String approve(@ShellOption(help = "The approval ID or run ID") String approvalId) {
        try {
            RunRecord record = executionService.approve(approvalId);
            return "Approved! Run status: " + record.getStatus();
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    @ShellMethod(key = "resume", value = "Resume a failed or pending run")
    public String resume(@ShellOption(help = "The run ID") String runId) {
        try {
            RunRecord record = executionService.resume(runId);
            return "Resumed! Run status: " + record.getStatus();
        } catch (Exception e) {
            return "Error: " + e.getMessage();
        }
    }

    @ShellMethod(key = "systems", value = "List registered systems")
    public String systems() {
        List<SystemManifest> systems = systemRegistryService.getAllSystems();
        if (systems.isEmpty()) {
            return "No systems registered";
        }

        StringBuilder sb = new StringBuilder("Registered systems:\n");
        for (SystemManifest sys : systems) {
            sb.append("  - ").append(sys.getId())
              .append(": ").append(sys.getName())
              .append(" (").append(sys.getMode()).append(")")
              .append(" [").append(sys.getRiskLevel()).append("]\n");
        }
        return sb.toString();
    }

    @ShellMethod(key = "list", value = "List recent runs")
    public String list(@ShellOption(help = "Number of runs to show", defaultValue = "10") int limit) {
        List<RunRecord> runs = executionService.listRuns(limit);
        if (runs.isEmpty()) {
            return "No runs found";
        }

        StringBuilder sb = new StringBuilder("Recent runs:\n");
        for (RunRecord record : runs) {
            String statusIcon = switch (record.getStatus()) {
                case "succeeded" -> "✅";
                case "failed" -> "❌";
                case "running" -> "🔄";
                case "awaiting_approval" -> "⏳";
                default -> "❓";
            };
            sb.append("  ").append(statusIcon)
              .append(" ").append(record.getRunId())
              .append(" ").append(record.getStatus())
              .append(" ").append(record.getSelectedSystem())
              .append("\n");
        }
        return sb.toString();
    }
}
