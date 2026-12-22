package com.claimit.controller;

import com.claimit.dto.Dtos.Me;
import com.claimit.dto.Dtos.Register;
import com.claimit.security.AppUser;
import com.claimit.service.RecordsService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

/** Login and logout are handled by Spring Security at /api/auth/login and /api/auth/logout. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final RecordsService records;

    public AuthController(RecordsService records) {
        this.records = records;
    }

    /** Reading the token makes Spring send the XSRF-TOKEN cookie. */
    @GetMapping("/csrf")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void csrf(CsrfToken token) {
        token.getToken();
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    void register(@Valid @RequestBody Register request) {
        records.register(request);
    }

    @GetMapping("/me")
    Me me(@AuthenticationPrincipal AppUser user) {
        return records.me(user);
    }
}
