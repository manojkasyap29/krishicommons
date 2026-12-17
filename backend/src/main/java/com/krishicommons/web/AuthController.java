package com.krishicommons.web;

import com.krishicommons.common.ApiException;
import com.krishicommons.dto.Dtos;
import com.krishicommons.service.AuthService;
import com.krishicommons.service.Mapper;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService auth;

    public AuthController(AuthService auth) {
        this.auth = auth;
    }

    @PostMapping("/otp/request")
    public Dtos.OtpResponse requestOtp(@Valid @RequestBody Dtos.OtpRequestBody body) {
        return auth.requestOtp(body.phone());
    }

    @PostMapping("/otp/verify")
    public Dtos.AuthResponse verifyOtp(@Valid @RequestBody Dtos.OtpVerifyBody body) {
        return auth.verifyOtp(body);
    }

    /** Single-step sign-in used by the demo: any identifier is accepted. */
    @PostMapping("/login")
    public Dtos.AuthResponse login(@Valid @RequestBody Dtos.LoginRequest body) {
        return auth.login(body);
    }

    @GetMapping("/me")
    public Dtos.ProfileView me() {
        var profile = auth.currentProfileOrNull();
        if (profile == null) throw ApiException.unauthorized();
        return Mapper.profile(profile);
    }
}
