package com.portfolio.payroll;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import java.util.Map;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties={"payroll.seed=false","payroll.auth.hr-password=test-secret","payroll.auth.viewer-password=viewer-demo","spring.datasource.url=jdbc:h2:mem:signup;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@ActiveProfiles("local")
class SignupIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired ViewerAccountRepository accounts;
    @Autowired BCryptPasswordEncoder encoder;
    static final String PASSWORD="Demo!Only2026";
    private org.springframework.test.web.servlet.ResultActions signup(Map<String,String> fields)throws Exception{
        return mvc.perform(post("/api/signup").contentType("application/json").content(mapper.writeValueAsString(fields)));
    }
    @Test void signupAndLoginDashboardSignout()throws Exception{
        signup(Map.of("username","QA_Reader","password",PASSWORD)).andExpect(status().isCreated())
            .andExpect(jsonPath("$.username").value("qa_reader")).andExpect(jsonPath("$.role").value("VIEWER")).andExpect(jsonPath("$.password").doesNotExist());
        mvc.perform(get("/api/session").with(httpBasic("QA_Reader",PASSWORD))).andExpect(status().isOk())
            .andExpect(jsonPath("$.canWrite").value(false)).andExpect(jsonPath("$.roles[0]").value("ROLE_VIEWER"));
        mvc.perform(get("/api/dashboard").with(httpBasic("qa_reader",PASSWORD))).andExpect(status().isOk());
        mvc.perform(get("/api/session")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/dashboard")).andExpect(status().isUnauthorized());
        ViewerAccount a=accounts.findById("qa_reader").orElseThrow();
        assertThat(a.passwordHash).isNotEqualTo(PASSWORD);
        assertThat(encoder.matches(PASSWORD,a.passwordHash)).isTrue();
    }
    @Test void duplicateCaseInsensitive()throws Exception{
        signup(Map.of("username","new_reader","password",PASSWORD)).andExpect(status().isCreated());
        signup(Map.of("username","NEW_READER","password","Different!2026")).andExpect(status().isConflict());
        mvc.perform(get("/api/session").with(httpBasic("new_reader",PASSWORD))).andExpect(status().isOk());
        mvc.perform(get("/api/session").with(httpBasic("new_reader","Different!2026"))).andExpect(status().isUnauthorized());
    }
    @Test void reservedNamesRejected()throws Exception{
        signup(Map.of("username","HR","password",PASSWORD)).andExpect(status().isBadRequest());
        signup(Map.of("username","viewer","password",PASSWORD)).andExpect(status().isConflict());
    }
    @Test void invalidSignup()throws Exception{
        signup(Map.of("username","a","password",PASSWORD)).andExpect(status().isBadRequest());
        signup(Map.of("username","valid_name","password","short")).andExpect(status().isBadRequest());
        signup(Map.of("username","valid_name","password","x".repeat(65))).andExpect(status().isBadRequest());
        signup(Map.of("username","valid_name")).andExpect(status().isBadRequest());
    }
    @Test void passwordMinimumBoundary()throws Exception{
        signup(Map.of("username","seven_char","password","Demo123")).andExpect(status().isBadRequest());
        assertThat(accounts.existsById("seven_char")).isFalse();
        signup(Map.of("username","eight_char","password","Demo!123")).andExpect(status().isCreated());
        mvc.perform(get("/api/session").with(httpBasic("eight_char","Demo!123"))).andExpect(status().isOk())
            .andExpect(jsonPath("$.canWrite").value(false));
    }
    @Test void escalationPayloadRejectedAndReadOnlyEnforced()throws Exception{
        signup(Map.of("username","bad_role","password",PASSWORD,"role","HR")).andExpect(status().isBadRequest());
        signup(Map.of("username","bad_roles","password",PASSWORD,"roles","HR")).andExpect(status().isBadRequest());
        assertThat(accounts.existsById("bad_role")).isFalse();
        signup(Map.of("username","reader_only","password",PASSWORD)).andExpect(status().isCreated());
        mvc.perform(post("/api/departments").with(httpBasic("reader_only",PASSWORD))
            .contentType("application/json").content("{\"code\":\"D\",\"name\":\"Demo\"}")).andExpect(status().isForbidden());
    }
}
