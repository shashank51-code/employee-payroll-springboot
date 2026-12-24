package com.portfolio.payroll;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

final class ApiModels {
    private ApiModels() {}
    record DepartmentInput(
        @NotBlank @Size(max=12) @Pattern(regexp="[A-Za-z0-9-]+") String code,
        @NotBlank @Size(max=80) String name
    ) {}
    record DepartmentView(Long id, String code, String name) {
        static DepartmentView of(Department d) { return new DepartmentView(d.id,d.code,d.name); }
    }
    record EmployeeInput(
        @NotBlank @Size(max=24) @Pattern(regexp="[A-Za-z0-9-]+") String employeeCode,
        @NotBlank @Size(max=100) String fullName,
        @NotBlank @Email @Size(max=160) String email,
        @NotBlank @Size(max=80) String jobTitle,
        @NotNull @Positive Long departmentId,
        @NotNull @DecimalMin("0.00") @Digits(integer=10,fraction=2) BigDecimal basicPay,
        @NotNull @DecimalMin("0.00") @Digits(integer=10,fraction=2) BigDecimal allowances,
        @NotNull @DecimalMin("0.00") @Digits(integer=10,fraction=2) BigDecimal deductions,
        @NotNull Boolean active
    ) {}
    record ActiveInput(@NotNull Boolean active) {}
    record EmployeeView(Long id, String employeeCode, String fullName, String email,
                        String jobTitle, DepartmentView department, BigDecimal basicPay,
                        BigDecimal allowances, BigDecimal deductions, BigDecimal grossPay, BigDecimal netPay,
                        boolean active) {
        static EmployeeView of(Employee e) {
            BigDecimal gross=e.basicPay.add(e.allowances);
            return new EmployeeView(e.id,e.employeeCode,e.fullName,e.email,e.jobTitle,DepartmentView.of(e.department),
                e.basicPay,e.allowances,e.deductions,gross,gross.subtract(e.deductions),e.active);
        }
    }
    record RunInput(@NotBlank String month, @Positive Long departmentId) {}
    record RunResult(String month, int eligible, int generated, int alreadyGenerated,
                     BigDecimal generatedNet, List<Long> generatedIds) {}
    record PayslipView(Long id, Long employeeId, String employeeCode, String employeeName,
                       String departmentCode,String departmentName,String month,
                       BigDecimal basicPay,BigDecimal allowances,BigDecimal deductions,
                       BigDecimal grossPay,BigDecimal netPay,Instant generatedAt) {
        static PayslipView of(Payslip s) { return new PayslipView(s.id,s.employee.id,s.employeeCode,s.employeeName,
            s.departmentCode,s.departmentName,s.payMonth,s.basicPay,s.allowances,s.deductions,
            s.grossPay,s.netPay,s.generatedAt); }
    }
    record DepartmentReport(String departmentCode,String departmentName,int employees,
                            BigDecimal gross,BigDecimal deductions,BigDecimal net) {}
    record Dashboard(String month,long employees,long activeEmployees,long departments,
                     int payslips,BigDecimal gross,BigDecimal deductions,BigDecimal net,
                     List<DepartmentReport> reports, List<PayslipView> recentPayslips) {}
    record SessionView(String username, List<String> roles, boolean canWrite) {}
}
