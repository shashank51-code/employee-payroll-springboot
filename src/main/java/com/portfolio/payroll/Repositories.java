package com.portfolio.payroll;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

interface DepartmentRepository extends JpaRepository<Department, Long> {
    boolean existsByCode(String code);
    List<Department> findAllByOrderByCodeAsc();
}
interface EmployeeRepository extends JpaRepository<Employee, Long> {
    boolean existsByEmployeeCode(String code);
    boolean existsByEmail(String email);
    List<Employee> findAllByOrderByEmployeeCodeAsc();
    // Consistent ascending order prevents run/run deadlocks; serializes generation for a row.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Employee e where e.active = true order by e.id")
    List<Employee> lockActiveEmployees();
}
interface PayslipRepository extends JpaRepository<Payslip, Long> {
    boolean existsByEmployeeIdAndPayMonth(Long employeeId, String month);
    List<Payslip> findAllByOrderByPayMonthDescEmployeeCodeAsc();
    List<Payslip> findByPayMonthOrderByEmployeeCodeAsc(String month);
}
