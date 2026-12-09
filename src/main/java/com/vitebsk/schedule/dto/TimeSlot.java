package com.vitebsk.schedule.dto;

import ai.timefold.solver.core.api.domain.common.PlanningId;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

public class TimeSlot {
    @PlanningId
    private Long id;
    private DayOfWeek dayOfWeek;
    @NotNull
    private LocalDate date;
    private LocalTime startTime;
    private LocalTime endTime;

    public TimeSlot() {

    }

    public TimeSlot(Long id, LocalDate date) {
        this.id = id;
        this.date = date;
        this.dayOfWeek = date.getDayOfWeek();

        if (this.dayOfWeek == DayOfWeek.SATURDAY) {
            this.startTime = LocalTime.of(9, 0);
            this.endTime = LocalTime.of(15, 0);
        } else if (this.dayOfWeek != DayOfWeek.SUNDAY) {
            this.startTime = LocalTime.of(8, 0);
            this.endTime = LocalTime.of(20, 0);
        } else throw new IllegalArgumentException("Sun is a day off");
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public void setDayOfWeek(DayOfWeek dayOfWeek) {
        this.dayOfWeek = dayOfWeek;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
        if (date != null) {
            this.dayOfWeek = date.getDayOfWeek();
            if (this.startTime == null || this.endTime == null) {
                if (this.dayOfWeek == DayOfWeek.SATURDAY) {
                    this.startTime = LocalTime.of(9, 0);
                    this.endTime = LocalTime.of(15, 0);
                } else if (this.dayOfWeek != DayOfWeek.SUNDAY) {
                    this.startTime = LocalTime.of(8, 0);
                    this.endTime = LocalTime.of(20, 0);
                }
            }
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public int getTotalMinutes() {
        if (startTime == null || endTime == null || date == null) {
            return 0;
        }
        int rawMinutes = (int) Duration.between(startTime, endTime).toMinutes();
        int lunchMinutes = (date.getDayOfWeek() == DayOfWeek.SATURDAY) ? 30 : 60;
        return Math.max(0, rawMinutes - lunchMinutes);
    }
}
