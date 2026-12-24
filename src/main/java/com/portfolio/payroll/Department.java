package com.portfolio.payroll;

import jakarta.persistence.*;

@Entity
@Table(name = "departments")
class Department {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @Column(nullable = false, length = 12, unique = true) String code;
    @Column(nullable = false, length = 80) String name;
    protected Department() {}
    Department(String code, String name) { this.code = code; this.name = name; }
}
