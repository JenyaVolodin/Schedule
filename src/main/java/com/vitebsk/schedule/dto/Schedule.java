package com.vitebsk.schedule.dto;

import ai.timefold.solver.core.api.domain.solution.PlanningEntityCollectionProperty;
import ai.timefold.solver.core.api.domain.solution.PlanningScore;
import ai.timefold.solver.core.api.domain.solution.PlanningSolution;
import ai.timefold.solver.core.api.domain.solution.ProblemFactCollectionProperty;
import ai.timefold.solver.core.api.domain.valuerange.ValueRangeProvider;
import ai.timefold.solver.core.api.score.HardSoftScore;
import jakarta.validation.Valid;

import java.time.LocalTime;
import java.util.List;

@PlanningSolution
public class Schedule {

    @ValueRangeProvider(id = "timeSlots")
    @ProblemFactCollectionProperty
    @Valid
    private List<TimeSlot> timeSlots;

    @ValueRangeProvider(id = "employees")
    @ProblemFactCollectionProperty
    private List<Employee> employees;

    @ValueRangeProvider(id = "lunchTimes")
    @ProblemFactCollectionProperty
    private List<LocalTime> possibleLunchStartTimes= List.of(
            LocalTime.of(10, 0),
            LocalTime.of(10, 15),
            LocalTime.of(10, 30),
            LocalTime.of(10, 45),
            LocalTime.of(11, 0),
            LocalTime.of(11, 15),
            LocalTime.of(11, 30),
            LocalTime.of(11, 45),
            LocalTime.of(12, 0),
            LocalTime.of(12, 15),
            LocalTime.of(12, 30),
            LocalTime.of(12, 45),
            LocalTime.of(13, 0),
            LocalTime.of(13, 15),
            LocalTime.of(13, 30),
            LocalTime.of(13, 45),
            LocalTime.of(14, 0),
            LocalTime.of(14, 15),
            LocalTime.of(14, 30),
            LocalTime.of(14, 45),
            LocalTime.of(15, 0)
    );

    @PlanningEntityCollectionProperty
    private List<Shift> shifts;

    @PlanningScore
    private HardSoftScore score;

    public Schedule() {

    }

    public Schedule(List<TimeSlot> timeSlots, List<Employee> employees, List<Shift> shifts, HardSoftScore score) {
        this.timeSlots = timeSlots;
        this.employees = employees;
        this.shifts = shifts;
        this.score = score;
    }

    public List<TimeSlot> getTimeSlots() {
        return timeSlots;
    }

    public void setTimeSlots(List<TimeSlot> timeSlots) {
        this.timeSlots = timeSlots;
    }

    public List<Employee> getEmployees() {
        return employees;
    }

    public void setEmployees(List<Employee> employees) {
        this.employees = employees;
    }

    public List<Shift> getShifts() {
        return shifts;
    }

    public void setShifts(List<Shift> shifts) {
        this.shifts = shifts;
    }

    public HardSoftScore getScore() {
        return score;
    }

    public void setScore(HardSoftScore score) {
        this.score = score;
    }

    public List<LocalTime> getPossibleLunchStartTimes() {
        return possibleLunchStartTimes;
    }

    public void setPossibleLunchStartTimes(List<LocalTime> possibleLunchStartTimes) {
        this.possibleLunchStartTimes = possibleLunchStartTimes;
    }
}
