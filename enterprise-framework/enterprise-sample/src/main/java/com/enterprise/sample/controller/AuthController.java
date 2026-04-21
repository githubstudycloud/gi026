package com.enterprise.sample.controller;

import com.enterprise.common.dto.Result;
import com.enterprise.sample.dto.UserDto;
import com.enterprise.sample.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authentication endpoints (public).
 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
@Tag(name = "Authentication", description = "Login and token management")
public class AuthController {

    private final UserService userService;

    @PostMapping("/login")
    @Operation(summary = "Login and obtain JWT tokens")
    public Result<UserDto.TokenResponse> login(@Valid @RequestBody UserDto.LoginRequest req) {
        return Result.ok(userService.login(req));
    }
}
