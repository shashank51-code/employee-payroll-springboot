package com.portfolio.payroll;

import static com.portfolio.payroll.ApiModels.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

@RestController
@RequestMapping("/api")
class PayrollController {
    private final PayrollService service;
    PayrollController(PayrollService service) {this.service=service;}

    @GetMapping("/session") SessionView session(Authentication auth) {
        var roles=auth.getAuthorities().stream().map(x->x.getAuthority()).toList();
        return new SessionView(auth.getName(),roles,roles.contains("ROLE_HR"));
    }
    @GetMapping("/departments") List<DepartmentView> departments(){return service.listDepartments();}
    @GetMapping("/departments/{id}") DepartmentView department(@PathVariable long id){return service.getDepartment(id);}
    @PostMapping("/departments") @ResponseStatus(HttpStatus.CREATED) DepartmentView createDepartment(@Valid @RequestBody DepartmentInput input){return service.createDepartment(input);}
    @PutMapping("/departments/{id}") DepartmentView updateDepartment(@PathVariable long id,@Valid @RequestBody DepartmentInput input){return service.updateDepartment(id,input);}

    @GetMapping("/employees") List<EmployeeView> employees(@RequestParam(required=false) String q,@RequestParam(required=false) Long departmentId,@RequestParam(required=false) Boolean active){return service.listEmployees(q,departmentId,active);}
    @GetMapping("/employees/{id}") EmployeeView employee(@PathVariable long id){return service.getEmployee(id);}
    @PostMapping("/employees") @ResponseStatus(HttpStatus.CREATED) EmployeeView createEmployee(@Valid @RequestBody EmployeeInput input){return service.createEmployee(input);}
    @PutMapping("/employees/{id}") EmployeeView updateEmployee(@PathVariable long id,@Valid @RequestBody EmployeeInput input){return service.updateEmployee(id,input);}
    @PatchMapping("/employees/{id}/active") EmployeeView active(@PathVariable long id,@Valid @RequestBody ActiveInput input){return service.setActive(id,input.active());}
    @GetMapping("/employees/{id}/payslips") List<PayslipView> history(@PathVariable long id,@RequestParam(required=false) String month){return service.listPayslips(month,null,null,id);}

    @PostMapping("/payroll/runs") RunResult run(@Valid @RequestBody RunInput input){return service.run(input);}
    @GetMapping("/payroll/months") List<String> months(){return service.months();}
    @GetMapping("/payslips") List<PayslipView> payslips(@RequestParam(required=false) String month,@RequestParam(required=false) String departmentCode,@RequestParam(required=false) String q){return service.listPayslips(month,departmentCode,q,null);}
    @GetMapping("/payslips/{id}") PayslipView payslip(@PathVariable long id){return service.getPayslip(id);}
    @GetMapping("/reports/departments") List<DepartmentReport> reports(@RequestParam String month){return service.departmentReports(PayrollService.month(month));}
    @GetMapping("/reports/departments/{code}") DepartmentReport report(@PathVariable String code,@RequestParam String month){return service.departmentReport(PayrollService.month(month),code);}
    @GetMapping("/dashboard") Dashboard dashboard(@RequestParam(required=false) String month){return service.dashboard(month);}
}
