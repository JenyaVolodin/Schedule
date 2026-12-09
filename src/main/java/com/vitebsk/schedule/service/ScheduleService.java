package com.vitebsk.schedule.service;

import ai.timefold.solver.core.api.score.HardSoftScore;
import ai.timefold.solver.core.api.solver.SolutionManager;
import com.vitebsk.schedule.dto.*;
import com.vitebsk.schedule.repository.EmployeeRepository;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class ScheduleService {

    private final EmployeeRepository employeeRepository;
    private final Map<UUID, Schedule> solutions = new ConcurrentHashMap<>();
    private final SolutionManager<Schedule, HardSoftScore> solutionManager;
    private volatile UUID lastJobId;

    public ScheduleService(EmployeeRepository employeeRepository, SolutionManager<Schedule, HardSoftScore> solutionManager) {
        this.employeeRepository = employeeRepository;
        this.solutionManager = solutionManager;
    }

    public Schedule buildProblem(int year, int month) {
        List<Employee> employees = employeeRepository.findAll();
        YearMonth ym = YearMonth.of(year, month);
        employees.forEach(employee -> employee.setAdjustedMonthlyMinutes(calculateAdjustedMonthlyMinutes(employee, ym)));

        List<TimeSlot> timeSlots = new ArrayList<>();
        List<Shift> shifts = new ArrayList<>();
        long slotId = 1;
        long shiftId = 1;

        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            LocalDate date = ym.atDay(day);
            if (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            TimeSlot slot = new TimeSlot(slotId++, date);
            timeSlots.add(slot);
            for (int i = 0; i < 9; i++) {
                shifts.add(new Shift(shiftId++, null, slot));
            }
        }

        Schedule problem = new Schedule();
        problem.setEmployees(employees);
        problem.setTimeSlots(timeSlots);
        problem.setShifts(shifts);
        return problem;
    }

    public void saveSolution(UUID jobId, Schedule solution) {
        solutions.put(jobId, solution);
        lastJobId = jobId;
    }

    private void trimExtraHours(Schedule solution) {
        if (solution == null || solution.getShifts() == null) return;

        Map<Long, List<Shift>> shiftsByEmployee = solution.getShifts().stream()
                .filter(s -> s.getEmployee() != null && s.getTimeSlot() != null)
                .collect(Collectors.groupingBy(s -> s.getEmployee().getId()));

        for (Employee emp : solution.getEmployees()) {
            List<Shift> empShifts = shiftsByEmployee.getOrDefault(emp.getId(), List.of()).stream()
                    .sorted(Comparator.comparing(s -> s.getTimeSlot().getDate()))
                    .toList();

            empShifts.forEach(s -> s.setCustomEndTime(null));

            int totalMinutes = empShifts.stream()
                    .mapToInt(Shift::getEffectiveMinutes)
                    .sum();
            int excessMinutes = totalMinutes - emp.getAdjustedMonthlyMinutes();

            int idx = empShifts.size() - 1;
            while (excessMinutes > 0 && idx >= 0) {
                Shift shift = empShifts.get(idx);
                int cut = Math.min(60, excessMinutes);

                LocalTime originalEnd = shift.getTimeSlot().getEndTime();
                shift.setCustomEndTime(originalEnd.minusMinutes(cut));

                excessMinutes -= cut;
                idx--;
            }
        }
    }

    public Schedule getSolution(UUID jobId) {
        return jobId != null ? solutions.get(jobId) : (lastJobId != null ? solutions.get(lastJobId) : null);
    }

    public String buildHtmlTable(UUID jobId) {
        Schedule solution = getSolution(jobId);
        if (solution == null) {
            return "<h3>Расписание еще не готово или не запущено.</h3>";
        }
        trimExtraHours(solution);
        LocalDate anyDate = solution.getTimeSlots().get(0).getDate();
        YearMonth ym = YearMonth.from(anyDate);
        List<LocalDate> allDates = new ArrayList<>(ym.lengthOfMonth());
        for (int day = 1; day <= ym.lengthOfMonth(); day++) {
            allDates.add(ym.atDay(day));
        }

        Map<Long, Map<LocalDate, Shift>> map = solution.getShifts().stream()
                .filter(s -> s.getEmployee() != null && s.getTimeSlot() != null)
                .collect(Collectors.groupingBy(
                        s -> s.getEmployee().getId(),
                        Collectors.toMap(s -> s.getTimeSlot().getDate(), s -> s, (a, b) -> a)
                ));

        StringBuilder html = new StringBuilder();
        html.append("<html><head><meta charset='UTF-8'><style>")
                .append("table { border-collapse: collapse; font-family: sans-serif; font-size: 11px; }")
                .append("th, td { border: 1px solid #999; padding: 4px 6px; text-align: center; }")
                .append("th { background: #f0f0f0; } ")
                .append(".sun-th { background: #ffe6e6; color: #b00; } ")
                .append(".sun-td { background: #fff5f5; color: #b00; } ")
                .append(".work { background: #e6f7e6; } ")
                .append(".trimmed { background: #fff8dc; } ")
                .append(".off { color: #aaa; } ")
                .append(".label-col { text-align: left; background: #fafafa; white-space: nowrap; font-weight: bold; } ")
                .append(".emp-border td, .emp-border th { border-bottom: 2px solid #444; }")
                .append("</style></head><body>");

        html.append("<h3>Оценка решения (Score): ").append(solution.getScore()).append("</h3>");
        long duplicateShifts = solution.getShifts().stream()
                .filter(s -> s.getEmployee() != null && s.getTimeSlot() != null)
                .collect(Collectors.groupingBy(
                        s -> s.getEmployee().getId() + "_" + s.getTimeSlot().getDate(),
                        Collectors.counting()))
                .values().stream()
                .filter(cnt -> cnt > 1)
                .count();
        if (duplicateShifts > 0) {
            html.append("<li style='color:red;'><b>Две смены в один день:</b> ").append(duplicateShifts).append("</li>");
        }
        html.append("</ul>");
        html.append("<table><tr><th>Сотрудник</th><th>Часы</th><th>Показатель</th>");

        for (LocalDate d : allDates) {
            boolean isSunday = d.getDayOfWeek() == DayOfWeek.SUNDAY;
            html.append("<th class='").append(isSunday ? "sun-th" : "").append("'>")
                    .append(d.getDayOfMonth()).append(".")
                    .append(String.format("%02d", d.getMonthValue())).append("<br>")
                    .append(d.getDayOfWeek().toString().substring(0, 3)).append("</th>");
        }
        html.append("</tr>");

        for (Employee emp : solution.getEmployees()) {
            Map<LocalDate, Shift> empShifts = map.getOrDefault(emp.getId(), Collections.emptyMap());
            double totalHours = empShifts.values().stream()
                    .mapToInt(Shift::getEffectiveMinutes)
                    .sum() / 60.0;

            html.append("<tr>")
                    .append("<td rowspan='4' style='text-align:left; white-space:nowrap; border-bottom: 2px solid #444;'><b>")
                    .append(emp.getName()).append("</b></td>")
                    .append("<td rowspan='4' style='border-bottom: 2px solid #444;'><b>")
                    .append(totalHours).append(" / ").append(emp.getAdjustedMonthlyMinutes() / 60.0)
                    .append("<td class='label-col'>Начало</td>");

            for (LocalDate d : allDates) {
                Shift s = empShifts.get(d);
                if (s != null) {
                    String cls = s.getCustomEndTime() != null ? "trimmed" : "work";
                    html.append("<td class='").append(cls).append("'>").append(s.getTimeSlot().getStartTime()).append("</td>");
                } else {
                    appendOffCell(html, emp, d);
                }
            }
            html.append("</tr>");

            html.append("<tr><td class='label-col'>Конец</td>");
            for (LocalDate d : allDates) {
                Shift s = empShifts.get(d);
                if (s != null) {
                    String cls = s.getCustomEndTime() != null ? "trimmed" : "work";
                    html.append("<td class='").append(cls).append("'>").append(s.getEffectiveEndTime()).append("</td>");
                } else {
                    appendOffCell(html, emp, d);
                }
            }
            html.append("</tr>");

            html.append("<tr><td class='label-col'>Начало обеда</td>");
            for (LocalDate d : allDates) {
                Shift s = empShifts.get(d);
                if (s != null) {
                    String cls = s.getCustomEndTime() != null ? "trimmed" : "work";
                    html.append("<td class='").append(cls).append("'>")
                            .append(s.getLunchStartTime() != null ? s.getLunchStartTime() : "-")
                            .append("</td>");
                } else {
                    appendOffCell(html, emp, d);
                }
            }
            html.append("</tr>");

            html.append("<tr class='emp-border'><td class='label-col'>Конец обеда</td>");
            for (LocalDate d : allDates) {
                Shift s = empShifts.get(d);
                if (s != null) {
                    String cls = s.getCustomEndTime() != null ? "trimmed" : "work";
                    html.append("<td class='").append(cls).append("'>")
                            .append(s.getLunchTimeEnd() != null ? s.getLunchTimeEnd() : "-")
                            .append("</td>");
                } else {
                    appendOffCell(html, emp, d);
                }
            }
            html.append("</tr>");
        }
        Map<LocalDate, Long> staffCountByDate = solution.getShifts().stream()
                .filter(s -> s.getEmployee() != null && s.getTimeSlot() != null)
                .collect(Collectors.groupingBy(
                        s -> s.getTimeSlot().getDate(),
                        Collectors.counting()
                ));

        html.append("<tr style='background: #e8eef5; font-weight: bold;'>")
                .append("<td colspan='3' style='text-align: right; padding-right: 10px;'>Всего человек в смену:</td>");

        for (LocalDate d : allDates) {
            if (d.getDayOfWeek() == DayOfWeek.SUNDAY) {
                html.append("<td class='sun-td'>0</td>");
            } else {
                long count = staffCountByDate.getOrDefault(d, 0L);
                String warnStyle = count < 6 ? " style='background: #ffcccc; color: #900;'" : "";
                html.append("<td").append(warnStyle).append(">").append(count).append("</td>");
            }
        }
        html.append("</tr>");

        html.append("</table></body></html>");
        return html.toString();
    }

    private void appendOffCell(StringBuilder html, Employee emp, LocalDate d) {
        if (d.getDayOfWeek() == DayOfWeek.SUNDAY) {
            html.append("<td class='sun-td'>Вс</td>");
            return;
        }
        String status = (emp.getVacation() != null && emp.getVacation().contains(d)) ? "Отпуск" :
                (emp.getDisability() != null && emp.getDisability().contains(d)) ? "Больн." : "Вых";
        html.append("<td class='off'>").append(status).append("</td>");
    }

    private int calculateAdjustedMonthlyMinutes(Employee employee, YearMonth yearMonth) {
        Set<LocalDate> vacation = employee.getVacation() == null ? Set.of() : new HashSet<>(employee.getVacation());

        Set<LocalDate> disability = employee.getDisability() == null ? Set.of() : new HashSet<>(employee.getDisability());

        int deductionMinutes = 0;

        for (int day = 1; day <= yearMonth.lengthOfMonth(); day++) {
            LocalDate date = yearMonth.atDay(day);
            if (date.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            if (vacation.contains(date)) {
                deductionMinutes += 8 * 60;
            }
            else if (disability.contains(date)) {
                TimeSlot timeSlot = new TimeSlot(0L, date);
                deductionMinutes += timeSlot.getTotalMinutes();
            }
        }
        return Math.max(0, employee.getMaxMonthlyMinutes() - deductionMinutes);
    }


}