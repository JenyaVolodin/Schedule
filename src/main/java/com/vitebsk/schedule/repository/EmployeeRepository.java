package com.vitebsk.schedule.repository;

import com.vitebsk.schedule.dto.Employee;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
}
