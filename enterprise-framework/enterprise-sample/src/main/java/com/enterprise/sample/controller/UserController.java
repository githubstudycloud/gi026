package com.enterprise.sample.controller;

import com.enterprise.common.annotation.OperationLog;
import com.enterprise.common.constant.AppConstants;
import com.enterprise.common.dto.PageResult;
import com.enterprise.common.dto.Result;
import com.enterprise.sample.dto.UserDto;
import com.enterprise.sample.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * User management REST controller.
 */
@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@Tag(name = "User Management", description = "CRUD operations for users")
@SecurityRequirement(name = "bearerAuth")
@OperationLog(module = "USER")
public class UserController {

    private final UserService userService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new user")
    @OperationLog(action = "REGISTER", recordParams = true)
    public Result<UserDto.Response> register(@Valid @RequestBody UserDto.CreateRequest req) {
        return Result.ok(userService.createUser(req), "User registered successfully");
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get user by ID")
    @PreAuthorize("hasRole('ADMIN') or #id == authentication.principal")
    public Result<UserDto.Response> getById(@PathVariable Long id) {
        return Result.ok(userService.getUserById(id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update user profile")
    @OperationLog(action = "UPDATE_PROFILE")
    @PreAuthorize("hasRole('ADMIN') or #id == authentication.principal")
    public Result<UserDto.Response> update(
            @PathVariable Long id,
            @Valid @RequestBody UserDto.UpdateRequest req) {
        return Result.ok(userService.updateUser(id, req));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete user (Admin only)")
    @OperationLog(action = "DELETE")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal String operator) {
        userService.deleteUser(id, operator);
        return Result.ok();
    }

    @GetMapping
    @Operation(summary = "List users with pagination")
    @PreAuthorize("hasRole('ADMIN')")
    public Result<PageResult<UserDto.Response>> list(
            @Parameter(description = "Page number (1-based)")
            @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "Page size")
            @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "Search keyword")
            @RequestParam(required = false) String keyword) {
        size = Math.min(size, AppConstants.MAX_SIZE);
        return Result.ok(userService.listUsers(page, size, keyword));
    }
}
