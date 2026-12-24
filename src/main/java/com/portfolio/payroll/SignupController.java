package com.portfolio.payroll;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.Valid;
import jakarta.persistence.EntityManager;
import org.springframework.transaction.annotation.Transactional;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.Locale;

@RestController
class SignupController {
    private final ViewerAccountRepository accounts;
    private final BCryptPasswordEncoder encoder;
    private final EntityManager entityManager;
    SignupController(ViewerAccountRepository accounts, BCryptPasswordEncoder encoder, EntityManager entityManager) {
        this.accounts=accounts;
        this.encoder=encoder;
        this.entityManager=entityManager;
    }

    record SignupInput(
        @NotBlank @Pattern(regexp="[A-Za-z0-9_]{3,32}",message="Use 3–32 letters, numbers or underscores") String username,
        @NotBlank @Pattern(regexp="[!-~]{12,64}",message="Use 12–64 printable ASCII characters, without spaces") String password
    ) {
        @JsonAnySetter public void rejectExtra(String key, JsonNode ignored) {
            throw new IllegalArgumentException("Unexpected signup property");
        }
    }

    record SignupResult(String username, String role) {}

    @Transactional
    @PostMapping("/api/signup")
    @ResponseStatus(HttpStatus.CREATED)
    SignupResult signup(@Valid @RequestBody SignupInput input) {
        String username=input.username().toLowerCase(Locale.ROOT);
        if(username.equals("hr") || username.equals("viewer") || accounts.existsById(username)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Username is unavailable");
        }
        entityManager.persist(new ViewerAccount(username,encoder.encode(input.password())));
        entityManager.flush();
        return new SignupResult(username,"VIEWER");
    }
}
