package com.portfolio.payroll;

import jakarta.persistence.*;
import java.math.BigDecimal;

@Entity
@Table(name = "employees")
class Employee {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Version Long version;
    @Column(nullable = false, length = 24, unique = true) String employeeCode;
    @Column(nullable = false, length = 100) String fullName;
    @Column(nullable = false, length = 160, unique = true) String email;
    @Column(nullable = false, length = 80) String jobTitle;
    @ManyToOne(optional = false, fetch = FetchType.EAGER) @JoinColumn(name = "department_id") Department department;
    @Column(nullable = false, precision = 14, scale = 2) BigDecimal basicPay;
    @Column(nullable = false, precision = 14, scale = 2) BigDecimal allowances;
    @Column(nullable = false, precision = 14, scale = 2) BigDecimal deductions;
    @Column(nullable = false) boolean active;
    protected Employee() {}
    Employee(String code, String name, String email, String title, Department department,
             BigDecimal basic, BigDecimal allowances, BigDecimal deductions, boolean active) {
        this.employeeCode = code; this.fullName = name; this.email = email; this.jobTitle = title;
        this.department = department; this.basicPay = basic; this.allowances = allowances;
        this.deductions = deductions; this.active = active;
    }
}
