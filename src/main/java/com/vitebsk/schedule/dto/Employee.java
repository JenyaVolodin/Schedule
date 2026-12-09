package com.vitebsk.schedule.dto;


import ai.timefold.solver.core.api.domain.common.PlanningId;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.util.List;

@Entity
public class Employee {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @PlanningId
    private Long id;
    private String name;
    @ElementCollection(fetch = FetchType.EAGER)
    private List<LocalDate> vacation;
    @ElementCollection(fetch = FetchType.EAGER)
    private List<LocalDate> disability;
    private int maxMonthlyHours;

    @Transient
    private int adjustedMonthlyMinutes;

    public Employee() {

    }

    public Employee(Long id, String name, List<LocalDate> vacation, List<LocalDate> disability, int maxMonthlyHours) {
        this.id = id;
        this.name = name;
        this.vacation = vacation;
        this.disability = disability;
        this.maxMonthlyHours = maxMonthlyHours;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<LocalDate> getVacation() {
        return vacation;
    }

    public void setVacation(List<LocalDate> vacation) {
        this.vacation = vacation;
    }

    public List<LocalDate> getDisability() {
        return disability;
    }

    public void setDisability(List<LocalDate> disability) {
        this.disability = disability;
    }

    public int getMaxMonthlyHours() {
        return maxMonthlyHours;
    }

    public void setMaxMonthlyHours(int maxMonthlyHours) {
        this.maxMonthlyHours = maxMonthlyHours;
    }

    public int getMaxMonthlyMinutes() {
        return maxMonthlyHours * 60;
    }

    public boolean isUnavailableOn(LocalDate date) {
        if (date == null) return false;
        return (vacation != null && vacation.contains(date))
                || (disability != null && disability.contains(date));
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof Employee other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return id != null ? id.hashCode() : System.identityHashCode(this);
    }

    public int getAdjustedMonthlyMinutes() {
        return adjustedMonthlyMinutes;
    }

    public void setAdjustedMonthlyMinutes(int adjustedMonthlyMinutes) {
        this.adjustedMonthlyMinutes = adjustedMonthlyMinutes;
    }
}
