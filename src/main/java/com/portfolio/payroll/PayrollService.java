package com.portfolio.payroll;

import static com.portfolio.payroll.ApiModels.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;
import java.util.function.Function;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;

@Service
@Transactional(readOnly = true)
class PayrollService {
    private final DepartmentRepository departments;
    private final EmployeeRepository employees;
    private final PayslipRepository payslips;

    PayrollService(DepartmentRepository departments, EmployeeRepository employees, PayslipRepository payslips) {
        this.departments=departments; this.employees=employees; this.payslips=payslips;
    }

    List<DepartmentView> listDepartments() { return departments.findAllByOrderByCodeAsc().stream().map(DepartmentView::of).toList(); }
    DepartmentView getDepartment(long id) { return DepartmentView.of(department(id)); }
    @Transactional DepartmentView createDepartment(DepartmentInput input) {
        String code=code(input.code());
        if(departments.existsByCode(code)) throw conflict("Department code already exists");
        return DepartmentView.of(departments.saveAndFlush(new Department(code,input.name().trim())));
    }
    @Transactional DepartmentView updateDepartment(long id,DepartmentInput input) {
        Department d=department(id); String next=code(input.code());
        if(!d.code.equals(next) && departments.existsByCode(next)) throw conflict("Department code already exists");
        d.code=next; d.name=input.name().trim(); return DepartmentView.of(departments.saveAndFlush(d));
    }

    List<EmployeeView> listEmployees(String q, Long departmentId, Boolean active) {
        if(departmentId!=null) department(departmentId);
        String term=q==null?"":q.trim().toLowerCase(Locale.ROOT);
        return employees.findAllByOrderByEmployeeCodeAsc().stream()
            .filter(e->departmentId==null || e.department.id.equals(departmentId))
            .filter(e->active==null || e.active==active)
            .filter(e->term.isBlank() || (e.employeeCode+" "+e.fullName+" "+e.email+" "+e.jobTitle+" "+e.department.name).toLowerCase(Locale.ROOT).contains(term))
            .map(EmployeeView::of).toList();
    }
    EmployeeView getEmployee(long id) { return EmployeeView.of(employee(id)); }
    @Transactional EmployeeView createEmployee(EmployeeInput input) {
        validatePay(input); String code=code(input.employeeCode()), email=input.email().trim().toLowerCase(Locale.ROOT);
        if(employees.existsByEmployeeCode(code)) throw conflict("Employee code already exists");
        if(employees.existsByEmail(email)) throw conflict("Email already exists");
        Employee e=new Employee(code,input.fullName().trim(),email,input.jobTitle().trim(),department(input.departmentId()),
            money(input.basicPay()),money(input.allowances()),money(input.deductions()),input.active());
        return EmployeeView.of(employees.saveAndFlush(e));
    }
    @Transactional EmployeeView updateEmployee(long id,EmployeeInput input) {
        validatePay(input); Employee e=employee(id); String nextCode=code(input.employeeCode()), nextEmail=input.email().trim().toLowerCase(Locale.ROOT);
        if(!e.employeeCode.equals(nextCode) && employees.existsByEmployeeCode(nextCode)) throw conflict("Employee code already exists");
        if(!e.email.equals(nextEmail) && employees.existsByEmail(nextEmail)) throw conflict("Email already exists");
        e.employeeCode=nextCode;e.email=nextEmail;e.fullName=input.fullName().trim();e.jobTitle=input.jobTitle().trim();
        e.department=department(input.departmentId());e.basicPay=money(input.basicPay());e.allowances=money(input.allowances());
        e.deductions=money(input.deductions());e.active=input.active();
        return EmployeeView.of(employees.saveAndFlush(e));
    }
    @Transactional EmployeeView setActive(long id,boolean active) {
        Employee e=employee(id);e.active=active;return EmployeeView.of(employees.saveAndFlush(e));
    }

    @Transactional RunResult run(RunInput input) {
        String m=month(input.month());
        if(input.departmentId()!=null) department(input.departmentId());
        List<Employee> eligible=employees.lockActiveEmployees().stream()
            .filter(e->input.departmentId()==null || e.department.id.equals(input.departmentId())).toList();
        List<Long> created=new ArrayList<>(); BigDecimal total=money(BigDecimal.ZERO); Instant now=Instant.now();
        for(Employee e:eligible) {
            if(!payslips.existsByEmployeeIdAndPayMonth(e.id,m)) {
                Payslip p=payslips.saveAndFlush(new Payslip(e,m,now)); created.add(p.id); total=total.add(p.netPay);
            }
        }
        return new RunResult(m,eligible.size(),created.size(),eligible.size()-created.size(),total,List.copyOf(created));
    }

    List<PayslipView> listPayslips(String inputMonth, String departmentCode, String q, Long employeeId) {
        if(employeeId!=null) employee(employeeId);
        String term=q==null?"":q.trim().toLowerCase(Locale.ROOT);
        List<Payslip> found=inputMonth==null || inputMonth.isBlank()
            ?payslips.findAllByOrderByPayMonthDescEmployeeCodeAsc()
            :payslips.findByPayMonthOrderByEmployeeCodeAsc(month(inputMonth));
        return found.stream()
            .filter(s->departmentCode==null || departmentCode.isBlank() || s.departmentCode.equalsIgnoreCase(departmentCode.trim()))
            .filter(s->employeeId==null || s.employee.id.equals(employeeId))
            .filter(s->term.isBlank() || (s.employeeCode+" "+s.employeeName).toLowerCase(Locale.ROOT).contains(term))
            .map(PayslipView::of).toList();
    }
    PayslipView getPayslip(long id) {
        return PayslipView.of(payslips.findById(id).orElseThrow(()->missing("Payslip not found")));
    }
    List<String> months() { return payslips.findAllByOrderByPayMonthDescEmployeeCodeAsc().stream().map(s->s.payMonth).distinct().toList(); }

    List<DepartmentReport> departmentReports(String inputMonth) {
        var slips=listPayslips(inputMonth,null,null,null);
        Map<String,List<PayslipView>> byDept=slips.stream().collect(Collectors.groupingBy(PayslipView::departmentCode,TreeMap::new,Collectors.toList()));
        return byDept.entrySet().stream().map(en-> {
            var group=en.getValue();
            return new DepartmentReport(en.getKey(),group.get(0).departmentName(),group.size(),
                sum(group,PayslipView::grossPay),sum(group,PayslipView::deductions),sum(group,PayslipView::netPay));
        }).toList();
    }
    DepartmentReport departmentReport(String month,String dept) {
        return departmentReports(month).stream().filter(r->r.departmentCode().equalsIgnoreCase(dept))
            .findFirst().orElseThrow(()->missing("No payslips for this department and month"));
    }
    Dashboard dashboard(String inputMonth) {
        String m=inputMonth==null || inputMonth.isBlank()?YearMonth.now().toString():month(inputMonth);
        List<EmployeeView> roster=listEmployees(null,null,null);
        List<PayslipView> slips=listPayslips(m,null,null,null);
        return new Dashboard(m,roster.size(),roster.stream().filter(EmployeeView::active).count(),departments.count(),
            slips.size(),sum(slips,PayslipView::grossPay),sum(slips,PayslipView::deductions),sum(slips,PayslipView::netPay),
            departmentReports(m),slips.stream().limit(5).toList());
    }
    private static BigDecimal sum(List<PayslipView> rows, Function<PayslipView,BigDecimal> getter) {
        return rows.stream().map(getter).reduce(money(BigDecimal.ZERO),BigDecimal::add);
    }
    private Department department(long id) { return departments.findById(id).orElseThrow(()->missing("Department not found")); }
    private Employee employee(long id) { return employees.findById(id).orElseThrow(()->missing("Employee not found")); }
    private static String code(String value) { return value.trim().toUpperCase(Locale.ROOT); }
    private static BigDecimal money(BigDecimal value) { return value.setScale(2,RoundingMode.UNNECESSARY); }
    private static void validatePay(EmployeeInput input) {
        if(input.deductions().compareTo(input.basicPay().add(input.allowances()))>0)
            throw new ResponseStatusException(BAD_REQUEST,"Deductions cannot exceed gross pay");
    }
    static String month(String value) {
        if(value==null || !value.matches("\\d{4}-\\d{2}")) throw new ResponseStatusException(BAD_REQUEST,"Month must be YYYY-MM");
        try { YearMonth m=YearMonth.parse(value);if(m.getYear()<2000 || m.getYear()>2100) throw new DateTimeParseException("range",value,0);return m.toString(); }
        catch(DateTimeParseException invalid) { throw new ResponseStatusException(BAD_REQUEST,"Enter a valid month from 2000-01 through 2100-12"); }
    }
    private static ResponseStatusException missing(String message) { return new ResponseStatusException(NOT_FOUND,message); }
    private static ResponseStatusException conflict(String message) { return new ResponseStatusException(CONFLICT,message); }
}
