package com.vitebsk.schedule.dto;

import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@PlanningEntity
public class Shift {

    @PlanningId
    private Long id;

    @PlanningVariable(allowsUnassigned = true, valueRangeProviderRefs = "employees")
    private Employee employee;

    private TimeSlot timeSlot;

    @PlanningVariable(valueRangeProviderRefs = "lunchTimes")
    private LocalTime lunchStartTime;

    private LocalTime customEndTime;

    public LocalTime getEffectiveEndTime() {
        if (customEndTime != null) {
            return customEndTime;
        }
        return timeSlot != null ? timeSlot.getEndTime() : null;
    }

    public int getEffectiveMinutes() {
        if (timeSlot == null) return 0;
        if (customEndTime == null) return timeSlot.getTotalMinutes();

        int raw = (int) java.time.Duration.between(timeSlot.getStartTime(), customEndTime).toMinutes();
        int lunch = (timeSlot.getDate().getDayOfWeek() == java.time.DayOfWeek.SATURDAY) ? 30 : 60;
        if (lunchStartTime != null && !customEndTime.isAfter(lunchStartTime)) {
            return Math.max(0, raw);
        }
        return Math.max(0, raw - lunch);
    }

    public Shift() {

    }

    public Shift(Long id, Employee employee, TimeSlot timeSlot) {
        this.id = id;
        this.employee = employee;
        this.timeSlot = timeSlot;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Employee getEmployee() {
        return employee;
    }

    public void setEmployee(Employee employee) {
        this.employee = employee;
    }

    public TimeSlot getTimeSlot() {
        return timeSlot;
    }

    public void setTimeSlot(TimeSlot timeSlot) {
        this.timeSlot = timeSlot;
    }

    public LocalTime getLunchStartTime() {
        return lunchStartTime;
    }

    public void setLunchStartTime(LocalTime lunchStartTime) {
        this.lunchStartTime = lunchStartTime;
    }

    public LocalTime getLunchTimeEnd(){
        if(lunchStartTime == null || timeSlot == null || timeSlot.getDate() == null){
            return null;
        }
        int duration = (timeSlot.getDate().getDayOfWeek() == DayOfWeek.SATURDAY) ? 30 : 60;
        return lunchStartTime.plusMinutes(duration);
    }

    public List<LunchSlotKey> getOccupiedLunchSlots() {
        if (lunchStartTime == null || timeSlot == null || timeSlot.getDate() == null) {
            return List.of();
        }
        int slotsCount = (timeSlot.getDate().getDayOfWeek() == DayOfWeek.SATURDAY) ? 2 : 4;
        List<LunchSlotKey> slots = new ArrayList<>(slotsCount);
        for (int i = 0; i < slotsCount; i++) {
            slots.add(new LunchSlotKey(timeSlot, lunchStartTime.plusMinutes(i * 15L)));
        }
        return slots;
    }

    public LocalTime getCustomEndTime() {
        return customEndTime;
    }

    public void setCustomEndTime(LocalTime customEndTime) {
        this.customEndTime = customEndTime;
    }
}
