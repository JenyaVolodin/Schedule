package com.vitebsk.schedule.config;

import com.vitebsk.schedule.dto.Employee;
import com.vitebsk.schedule.repository.EmployeeRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class DataInitializer {

    @Bean
    CommandLineRunner initEmployees(EmployeeRepository repository) {
        return args -> {
            if (repository.count() == 0) {
                List<LocalDate> vacation = new ArrayList<>();
                List<LocalDate> disability = new ArrayList<>();
                vacation.add(LocalDate.of(2026,12,10));
                disability.add(LocalDate.of(2026,12,15));
                List<Employee> staff = List.of(
                        new Employee(null, "Иванов И.И.", vacation, null, 168),
                        new Employee(null, "Петров П.П.", null, disability, 168),
                        new Employee(null, "Сидоров С.С.", null, null, 168),
                        new Employee(null, "Смирнова А.В.", null, null, 168),
                        new Employee(null, "Кузнецов Д.А.", null, null, 168),
                        new Employee(null, "Попова Е.С.", null, null, 168),
                        new Employee(null, "Васильев М.И.", null, null, 168),
                        new Employee(null, "Новикова О.Н.", null, null, 168),
                        new Employee(null, "Федоров К.Л.", null, null, 168),
                        new Employee(null, "Морозова Т.В.", null, null, 168),
                        new Employee(null, "Волков А.Г.", null, null, 168),
                        new Employee(null, "Алексеева Н.П.", null, null, 168),
                        new Employee(null, "Лебедев Р.О.", null, null, 168)
                );
                repository.saveAll(staff);
            }
        };
    }
}