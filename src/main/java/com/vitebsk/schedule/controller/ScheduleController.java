package com.vitebsk.schedule.controller;

import ai.timefold.solver.core.api.solver.SolverManager;
import ai.timefold.solver.core.api.solver.SolverStatus;
import com.vitebsk.schedule.dto.Schedule;
import com.vitebsk.schedule.service.ScheduleService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/schedule")
public class ScheduleController {

    private final ScheduleService scheduleService;
    private final SolverManager<Schedule> solverManager;

    public ScheduleController(ScheduleService scheduleService, SolverManager<Schedule> solverManager) {
        this.scheduleService = scheduleService;
        this.solverManager = solverManager;
    }

    @PostMapping("/create")
    public Map<String, Object> startSolving(@RequestParam(defaultValue = "2026") int year,
                                            @RequestParam(defaultValue = "12") int month) {
        UUID jobId = UUID.randomUUID();
        Schedule problem = scheduleService.buildProblem(year, month);

        solverManager.solveBuilder()
                .withProblemId(jobId)
                .withProblem(problem)
                .withBestSolutionEventConsumer(event ->
                        scheduleService.saveSolution(jobId, event.solution()))
                .withExceptionHandler((id, throwable) ->
                        throwable.printStackTrace())
                .run();

        return Map.of("jobId", jobId, "status", solverManager.getSolverStatus(jobId));
    }

    @GetMapping("/status/{jobId}")
    public Map<String, Object> getStatus(@PathVariable UUID jobId) {
        SolverStatus status = solverManager.getSolverStatus(jobId);
        Schedule currentBest = scheduleService.getSolution(jobId);
        return Map.of(
                "jobId", jobId,
                "status", status,
                "score", currentBest != null && currentBest.getScore() != null ? currentBest.getScore().toString() : "N/A"
        );
    }

    @GetMapping(path = "/table", produces = MediaType.TEXT_HTML_VALUE)
    public String getTable(@RequestParam(required = false) UUID jobId) {
        return scheduleService.buildHtmlTable(jobId);
    }
}