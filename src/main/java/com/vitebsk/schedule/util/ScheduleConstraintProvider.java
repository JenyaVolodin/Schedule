package com.vitebsk.schedule.util;

import ai.timefold.solver.core.api.score.HardSoftScore;
import ai.timefold.solver.core.api.score.stream.*;
import ai.timefold.solver.core.api.score.stream.common.SequenceChain;
import com.vitebsk.schedule.dto.Employee;
import com.vitebsk.schedule.dto.Shift;
import com.vitebsk.schedule.dto.TimeSlot;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.function.Function;

@Component
public class ScheduleConstraintProvider implements ConstraintProvider {

    @Override
    public Constraint[] defineConstraints(ConstraintFactory constraintFactory) {
        return new Constraint[]{
                oneShiftPerDay(constraintFactory),
                unavailableEmployee(constraintFactory),
                minSixEmployeesPerDay(constraintFactory),
                emptyDayConflict(constraintFactory),
                minMonthlyHours(constraintFactory),
                balanceWorkload(constraintFactory),
                validLunchWindow(constraintFactory),
                maxTwoEmployeesOnLunch(constraintFactory),
                maxOvertimeForTrimming(constraintFactory),
                minimizeTrimmedMinutes(constraintFactory),
                softMaxTwoConsecutiveDays(constraintFactory),
                hardMaxThreeConsecutiveDays(constraintFactory),
                fairMaxBreakDistribution(constraintFactory)
        };
    }

    Constraint oneShiftPerDay(ConstraintFactory constraintFactory) {
        return constraintFactory
                .forEachUniquePair(Shift.class,
                        Joiners.equal(Shift::getEmployee),
                        Joiners.equal(shift -> shift.getTimeSlot().getDate()))
                .penalize(HardSoftScore.ofHard(100))
                .asConstraint("One shift per day conflict");
    }

    Constraint unavailableEmployee(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .filter(shift -> {
                    LocalDate date = shift.getTimeSlot().getDate();
                    return shift.getEmployee().isUnavailableOn(date);
                })
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Employee is unavailable");
    }

    Constraint minSixEmployeesPerDay(ConstraintFactory constraintFactory) {
        return constraintFactory
                .forEach(Shift.class)
                .groupBy(Shift::getTimeSlot, ConstraintCollectors.countDistinct(Shift::getEmployee))
                .filter(((timeSlot, count) -> count < 6))
                .penalize(HardSoftScore.ONE_HARD, ((timeSlot, count) -> 6 - count))
                .asConstraint("Min six employees per day");
    }

    Constraint emptyDayConflict(ConstraintFactory constraintFactory) {
        return constraintFactory
                .forEach(TimeSlot.class)
                .ifNotExists(Shift.class, Joiners.equal(Function.identity(), Shift::getTimeSlot))
                .penalize(HardSoftScore.ONE_HARD, timeSlot -> 6)
                .asConstraint("No employees assigned");
    }

    Constraint minMonthlyHours(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .groupBy(Shift::getEmployee,
                        ConstraintCollectors.sum(shift -> shift.getTimeSlot().getTotalMinutes()))
                .complement(Employee.class, employee -> 0L)
                .filter((employee, totalMinutes) -> totalMinutes < employee.getMaxMonthlyMinutes())
                .penalize(HardSoftScore.ONE_HARD,
                        (employee, totalMinutes) -> (int) (employee.getMaxMonthlyMinutes() - totalMinutes))
                .asConstraint("Under monthly hours norm");
    }

    Constraint maxOvertimeForTrimming(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .groupBy(Shift::getEmployee,
                        ConstraintCollectors.sum(shift -> shift.getTimeSlot().getTotalMinutes()))
                .filter((employee, totalMinutes) -> totalMinutes > employee.getMaxMonthlyMinutes() + 300)
                .penalize(HardSoftScore.ONE_HARD,
                        (employee, totalMinutes) -> (int) (totalMinutes - (employee.getMaxMonthlyMinutes() + 300)))
                .asConstraint("Too many hours to trim");
    }

    Constraint minimizeTrimmedMinutes(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .groupBy(Shift::getEmployee,
                        ConstraintCollectors.sum(shift -> shift.getTimeSlot().getTotalMinutes()))
                .filter((employee, totalMinutes) -> totalMinutes > employee.getMaxMonthlyMinutes())
                .penalize(HardSoftScore.ONE_SOFT,
                        (employee, totalMinutes) -> (int) ((totalMinutes - employee.getMaxMonthlyMinutes()) * 50))
                .asConstraint("Minimize trimmed minutes");
    }

    Constraint balanceWorkload(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .groupBy(Shift::getEmployee, ConstraintCollectors.sum(s -> s.getTimeSlot().getTotalMinutes()))
                .complement(Employee.class, employee -> 0L)
                .groupBy(ConstraintCollectors.toList((employee, minutes) -> minutes))
                .penalize(HardSoftScore.ONE_SOFT, (List<Long> allMinutes) -> {
                    double avg = allMinutes.stream().mapToLong(Long::longValue).average().orElse(0.0);
                    return allMinutes.stream().mapToInt(m -> (int) Math.abs(m - avg)).sum();
                })
                .asConstraint("Balance workload");
    }

    Constraint validLunchWindow(ConstraintFactory constraintFactory) {
        return constraintFactory
                .forEach(Shift.class)
                .filter(shift -> {
                    DayOfWeek day = shift.getTimeSlot().getDate().getDayOfWeek();
                    LocalTime start = shift.getLunchStartTime();
                    LocalTime end = shift.getLunchTimeEnd();

                    if (day == DayOfWeek.SATURDAY) {
                        return start.isBefore(LocalTime.of(10, 0)) || end.isAfter(LocalTime.of(13, 0));
                    }
                    return start.isBefore(LocalTime.of(11, 0)) || end.isAfter(LocalTime.of(16, 0));
                })
                .penalize(HardSoftScore.ONE_HARD)
                .asConstraint("Lunch outside allowed window");
    }

    Constraint maxTwoEmployeesOnLunch(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .flattenLast(Shift::getOccupiedLunchSlots)
                .groupBy(Function.identity(), ConstraintCollectors.count())
                .filter((lunchSlotKey, count) -> count > 2)
                .penalize(HardSoftScore.ONE_HARD,
                        (lunchSlotKey, count) -> (int) (count - 2))
                .asConstraint("Max two employees on lunch at the same time");
    }

    Constraint softMaxTwoConsecutiveDays(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .groupBy(Shift::getEmployee,
                        ConstraintCollectors.toConsecutiveSequences(
                                shift -> (int) shift.getTimeSlot().getDate().toEpochDay()))
                .flattenLast(SequenceChain::getConsecutiveSequences)
                .filter((employee, sequence) -> sequence.getLength() == 3)
                .penalize(HardSoftScore.ONE_SOFT, (employee, sequence) -> 50000)
                .asConstraint("Avoid 3 consecutive work days");
    }

    Constraint hardMaxThreeConsecutiveDays(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .groupBy(Shift::getEmployee,
                        ConstraintCollectors.toConsecutiveSequences(
                                shift -> (int) shift.getTimeSlot().getDate().toEpochDay()))
                .flattenLast(SequenceChain::getConsecutiveSequences)
                .filter((employee, sequence) -> sequence.getLength() >= 4)
                .penalize(HardSoftScore.ONE_HARD,
                        (employee, sequence) -> sequence.getLength() - 3)
                .asConstraint("Max 3 consecutive work days hard limit");
    }

    Constraint fairMaxBreakDistribution(ConstraintFactory factory) {
        return factory.forEach(Shift.class)
                .groupBy(Shift::getEmployee,
                        ConstraintCollectors.toList(shift -> shift.getTimeSlot().getDate()))
                .complement(Employee.class, emp -> List.of())
                .map((emp, dates) -> emp,
                        (emp, dates) -> getMaxDaysOffStreak(dates))
                .groupBy(ConstraintCollectors.toList((emp, maxBreak) -> maxBreak))
                .penalize(HardSoftScore.ONE_SOFT, (List<Integer> maxBreaks) -> {
                    int min = maxBreaks.stream().mapToInt(Integer::intValue).min().orElse(0);
                    int max = maxBreaks.stream().mapToInt(Integer::intValue).max().orElse(0);
                    int spreadPenalty = (max - min) * 25000;
                    int individualPenalty = maxBreaks.stream().mapToInt(b -> (max - b) * 10000).sum();
                    return spreadPenalty + individualPenalty;
                })
                .asConstraint("Fair distribution of long days off");
    }

    private int getMaxDaysOffStreak(List<LocalDate> workDates) {
        if (workDates == null || workDates.size() < 2) {
            return 0;
        }
        List<LocalDate> sorted = workDates.stream().sorted().toList();
        int maxBreak = 0;
        for (int i = 1; i < sorted.size(); i++) {
            int daysOff = (int) java.time.temporal.ChronoUnit.DAYS.between(sorted.get(i - 1), sorted.get(i)) - 1;
            if (daysOff > maxBreak) {
                maxBreak = daysOff;
            }
        }
        return maxBreak;
    }
}
