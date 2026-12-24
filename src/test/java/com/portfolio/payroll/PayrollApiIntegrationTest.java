package com.portfolio.payroll;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import java.util.Map;
import java.util.LinkedHashMap;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"payroll.seed=false","payroll.auth.hr-password=test-secret","payroll.auth.viewer-password=viewer-demo"})
@AutoConfigureMockMvc
@ActiveProfiles("local")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class PayrollApiIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    static long departmentId, employeeId, slipId;
    static final String MONTH="2026-11";
    private MockHttpServletRequestBuilder hr(MockHttpServletRequestBuilder b){return b.with(httpBasic("hr","test-secret"));}
    private MockHttpServletRequestBuilder viewer(MockHttpServletRequestBuilder b){return b.with(httpBasic("viewer","viewer-demo"));}
    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder b,Object obj)throws Exception{return b.contentType("application/json").content(mapper.writeValueAsString(obj));}
    private JsonNode parse(MvcResult r)throws Exception{return mapper.readTree(r.getResponse().getContentAsString());}
    private Map<String,Object> employee(String basic,String allowance,String deduction){
        Map<String,Object> v=new LinkedHashMap<>();v.put("employeeCode","E-001");v.put("fullName","Synthetic Test");v.put("email","synthetic@example.invalid");
        v.put("jobTitle","Test Engineer");v.put("departmentId",departmentId);v.put("basicPay",basic);v.put("allowances",allowance);v.put("deductions",deduction);v.put("active",true);return v;
    }

    @Test @Order(1) void endpoint01_sessionViewer()throws Exception{
        mvc.perform(viewer(get("/api/session"))).andExpect(status().isOk()).andExpect(jsonPath("$.username").value("viewer")).andExpect(jsonPath("$.canWrite").value(false));
    }
    @Test @Order(2) void endpoint02_createDepartment()throws Exception{
        departmentId=parse(mvc.perform(hr(body(post("/api/departments"),Map.of("code","tst","name","Testing")))).andExpect(status().isCreated()).andExpect(jsonPath("$.code").value("TST")).andReturn()).get("id").asLong();
        assertThat(departmentId).isPositive();
    }
    @Test @Order(3) void endpoint03_listDepartments()throws Exception{
        mvc.perform(viewer(get("/api/departments"))).andExpect(status().isOk()).andExpect(jsonPath("$[0].code").value("TST"));
    }
    @Test @Order(4) void endpoint04_getDepartment()throws Exception{
        mvc.perform(viewer(get("/api/departments/{id}",departmentId))).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Testing"));
    }
    @Test @Order(5) void endpoint05_updateDepartment()throws Exception{
        mvc.perform(hr(body(put("/api/departments/{id}",departmentId),Map.of("code","TST","name","Quality Engineering")))).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Quality Engineering"));
    }
    @Test @Order(6) void endpoint06_createEmployee()throws Exception{
        JsonNode e=parse(mvc.perform(hr(body(post("/api/employees"),employee("10000.10","1000.20","500.30")))).andExpect(status().isCreated()).andExpect(jsonPath("$.netPay").value(10500.0)).andReturn());
        employeeId=e.get("id").asLong(); assertThat(employeeId).isPositive();
    }
    @Test @Order(7) void endpoint07_employeeSearchAndDepartment()throws Exception{
        mvc.perform(viewer(get("/api/employees").param("q","synthetic").param("departmentId",String.valueOf(departmentId)).param("active","true")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].employeeCode").value("E-001"));
        mvc.perform(viewer(get("/api/employees").param("q","missing"))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }
    @Test @Order(8) void endpoint08_getEmployee()throws Exception{
        mvc.perform(viewer(get("/api/employees/{id}",employeeId))).andExpect(status().isOk()).andExpect(jsonPath("$.department.code").value("TST")).andExpect(jsonPath("$.grossPay").value(11000.3));
    }
    @Test @Order(9) void endpoint09_runPayrollIdempotent()throws Exception{
        var params=Map.of("month",MONTH,"departmentId",departmentId);
        JsonNode run=parse(mvc.perform(hr(body(post("/api/payroll/runs"),params))).andExpect(status().isOk()).andExpect(jsonPath("$.generated").value(1)).andExpect(jsonPath("$.generatedNet").value(10500.0)).andReturn());
        slipId=run.path("generatedIds").get(0).asLong();
        mvc.perform(hr(body(post("/api/payroll/runs"),params))).andExpect(status().isOk()).andExpect(jsonPath("$.alreadyGenerated").value(1)).andExpect(jsonPath("$.generated").value(0));
    }
    @Test @Order(10) void endpoint10_payslipListAndSearch()throws Exception{
        mvc.perform(viewer(get("/api/payslips").param("month",MONTH).param("q","E-001").param("departmentCode","TST")))
            .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].employeeName").value("Synthetic Test"));
    }
    @Test @Order(11) void endpoint11_payslipDetail()throws Exception{
        mvc.perform(viewer(get("/api/payslips/{id}",slipId))).andExpect(status().isOk()).andExpect(jsonPath("$.month").value(MONTH)).andExpect(jsonPath("$.grossPay").value(11000.3)).andExpect(jsonPath("$.netPay").value(10500.0));
    }
    @Test @Order(12) void endpoint12_employeeHistory()throws Exception{
        mvc.perform(viewer(get("/api/employees/{id}/payslips",employeeId))).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].employeeCode").value("E-001"));
    }
    @Test @Order(13) void endpoint13_months()throws Exception{
        mvc.perform(viewer(get("/api/payroll/months"))).andExpect(status().isOk()).andExpect(jsonPath("$[0]").value(MONTH));
    }
    @Test @Order(14) void endpoint14_departmentsReport()throws Exception{
        mvc.perform(viewer(get("/api/reports/departments").param("month",MONTH))).andExpect(status().isOk())
            .andExpect(jsonPath("$[0].departmentCode").value("TST")).andExpect(jsonPath("$[0].employees").value(1)).andExpect(jsonPath("$[0].net").value(10500.0));
    }
    @Test @Order(15) void endpoint15_departmentReportDetail()throws Exception{
        mvc.perform(viewer(get("/api/reports/departments/TST").param("month",MONTH))).andExpect(status().isOk()).andExpect(jsonPath("$.gross").value(11000.3)).andExpect(jsonPath("$.deductions").value(500.3));
    }
    @Test @Order(16) void endpoint16_dashboardAggregates()throws Exception{
        mvc.perform(viewer(get("/api/dashboard").param("month",MONTH))).andExpect(status().isOk())
            .andExpect(jsonPath("$.employees").value(1)).andExpect(jsonPath("$.activeEmployees").value(1)).andExpect(jsonPath("$.payslips").value(1)).andExpect(jsonPath("$.net").value(10500.0));
    }
    @Test @Order(17) void endpoint17_updateEmployeeAndSnapshotUnchanged()throws Exception{
        Map<String,Object> revised=employee("13000","1500","700");
        revised.put("fullName","Renamed Synthetic Test");
        mvc.perform(hr(body(put("/api/employees/{id}",employeeId),revised))).andExpect(status().isOk()).andExpect(jsonPath("$.netPay").value(13800));
        mvc.perform(viewer(get("/api/payslips/{id}",slipId))).andExpect(status().isOk()).andExpect(jsonPath("$.employeeName").value("Synthetic Test")).andExpect(jsonPath("$.netPay").value(10500.0));
    }
    @Test @Order(18) void endpoint18_activeToggleAndInactiveExclusion()throws Exception{
        mvc.perform(hr(body(patch("/api/employees/{id}/active",employeeId),Map.of("active",false)))).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(hr(body(post("/api/payroll/runs"),Map.of("month","2026-12")))).andExpect(status().isOk()).andExpect(jsonPath("$.eligible").value(0)).andExpect(jsonPath("$.generated").value(0));
        mvc.perform(hr(body(patch("/api/employees/{id}/active",employeeId),Map.of("active",true)))).andExpect(status().isOk()).andExpect(jsonPath("$.active").value(true));
    }
    @Test @Order(19) void edge01_unauthenticatedApiDenied()throws Exception{
        mvc.perform(get("/api/employees")).andExpect(status().isUnauthorized());
    }
    @Test @Order(20) void edge02_viewerCannotWrite()throws Exception{
        mvc.perform(viewer(body(post("/api/payroll/runs"),Map.of("month",MONTH)))).andExpect(status().isForbidden());
    }
    @Test @Order(21) void edge03_wrongPasswordDenied()throws Exception{
        mvc.perform(get("/api/session").with(httpBasic("hr","wrong"))).andExpect(status().isUnauthorized());
    }
    @Test @Order(22) void edge04_duplicateCodeConflict()throws Exception{
        mvc.perform(hr(body(post("/api/departments"),Map.of("code","TST","name","Duplicate")))).andExpect(status().isConflict());
        mvc.perform(hr(body(post("/api/employees"),employee("10000","1000","500")))).andExpect(status().isConflict());
    }
    @Test @Order(23) void edge05_decimalValidation()throws Exception{
        mvc.perform(hr(body(post("/api/employees"),employee("10000.999","1000","500")))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.basicPay").exists());
    }
    @Test @Order(24) void edge06_negativeValidation()throws Exception{
        mvc.perform(hr(body(post("/api/employees"),employee("-1","1000","0")))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.basicPay").exists());
    }
    @Test @Order(25) void edge07_deductionsCannotExceedGross()throws Exception{
        mvc.perform(hr(body(post("/api/employees"),employee("10","0","11")))).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Deductions cannot exceed gross pay"));
    }
    @Test @Order(26) void edge08_invalidPayMonth()throws Exception{
        mvc.perform(hr(body(post("/api/payroll/runs"),Map.of("month","2026-13")))).andExpect(status().isBadRequest());
        mvc.perform(viewer(get("/api/reports/departments").param("month","x"))).andExpect(status().isBadRequest());
    }
    @Test @Order(27) void edge09_missingResource()throws Exception{
        mvc.perform(viewer(get("/api/employees/999999"))).andExpect(status().isNotFound());
        mvc.perform(viewer(get("/api/payslips/999999"))).andExpect(status().isNotFound());
    }
    @Test @Order(28) void edge10_emptyPeriod()throws Exception{
        mvc.perform(viewer(get("/api/dashboard").param("month","2030-01"))).andExpect(status().isOk()).andExpect(jsonPath("$.payslips").value(0)).andExpect(jsonPath("$.net").value(0));
    }
    @Test @Order(29) void edge11_publicHealthAndUi()throws Exception{
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/config.js")).andExpect(status().isOk());
    }
}
