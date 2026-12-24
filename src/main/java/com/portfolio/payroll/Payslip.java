package com.portfolio.payroll;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "payslips", uniqueConstraints = @UniqueConstraint(name = "uq_employee_month", columnNames = {"employee_id", "pay_month"}))
class Payslip {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "employee_id") Employee employee;
    @Column(nullable = false, length = 24) String employeeCode;
    @Column(nullable = false, length = 100) String employeeName;
    @Column(nullable = false, length = 12) String departmentCode;
    @Column(nullable = false, length = 80) String departmentName;
    @Column(nullable = false, length = 7) String payMonth;
    @Column(nullable = false, precision = 14, scale = 2) BigDecimal basicPay;
    @Column(nullable = false, precision = 14, scale = 2) BigDecimal allowances;
    @Column(nullable = false, precision = 14, scale = 2) BigDecimal deductions;
    @Column(nullable = false, precision = 14, scale = 2) BigDecimal grossPay;
    @Column(nullable = false, precision = 14, scale = 2) BigDecimal netPay;
    @Column(nullable = false) Instant generatedAt;

    protected Payslip() {}
    Payslip(Employee e, String month, Instant generatedAt) {
        this.employee = e; this.employeeCode = e.employeeCode; this.employeeName = e.fullName;
        this.departmentCode = e.department.code; this.departmentName = e.department.name;
        this.payMonth = month; this.basicPay = e.basicPay; this.allowances = e.allowances;
        this.deductions = e.deductions;
        this.grossPay = basicPay.add(allowances);
        this.netPay = grossPay.subtract(deductions);
        this.generatedAt = generatedAt;
    }
}
