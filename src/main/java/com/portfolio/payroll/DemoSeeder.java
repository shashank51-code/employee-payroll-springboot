package com.portfolio.payroll;

import static com.portfolio.payroll.ApiModels.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.time.YearMonth;

@Component
@ConditionalOnProperty(name="payroll.seed",havingValue="true")
class DemoSeeder implements CommandLineRunner {
    private final PayrollService service;
    DemoSeeder(PayrollService service){this.service=service;}
    @Override public void run(String...args) {
        if(!service.listDepartments().isEmpty()) return;
        long engineering=service.createDepartment(new DepartmentInput("ENG","Engineering")).id();
        long qa=service.createDepartment(new DepartmentInput("QA","Quality Engineering")).id();
        long ops=service.createDepartment(new DepartmentInput("OPS","Operations")).id();
        long finance=service.createDepartment(new DepartmentInput("FIN","Finance")).id();
        add("D-101","Sample Employee A","Backend Developer",engineering,"48000","6000","2200");
        add("D-102","Sample Employee B","Software Engineer",engineering,"53000","7000","2500");
        add("D-103","Sample Employee C","QA Analyst",qa,"38000","4500","1800");
        add("D-104","Sample Employee D","Test Engineer",qa,"40000","5000","2000");
        add("D-105","Sample Employee E","Operations Associate",ops,"32000","3500","1500");
        add("D-106","Sample Employee F","Finance Associate",finance,"42000","4000","1900");
        service.run(new RunInput(YearMonth.now().minusMonths(2).toString(),null));
        service.run(new RunInput(YearMonth.now().minusMonths(1).toString(),null));
        service.run(new RunInput(YearMonth.now().toString(),null));
    }
    private void add(String code,String name,String title,long department,String basic,String allowances,String deductions){
        service.createEmployee(new EmployeeInput(code,name,code.toLowerCase()+"@example.invalid",title,department,
            new BigDecimal(basic),new BigDecimal(allowances),new BigDecimal(deductions),true));
    }
}
