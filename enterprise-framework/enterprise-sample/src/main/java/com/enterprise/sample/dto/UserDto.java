package com.enterprise.sample.dto;

import com.enterprise.sample.entity.User;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

public class UserDto {

    @Data
    public static class CreateRequest {
        @NotBlank(message = "Username is required")
        @Size(min = 3, max = 64, message = "Username must be 3-64 characters")
        private String username;

        @NotBlank(message = "Password is required")
        @Size(min = 8, max = 64, message = "Password must be 8-64 characters")
        private String password;

        @NotBlank(message = "Email is required")
        @Email(message = "Invalid email format")
        private String email;

        private String phone;
        private String fullName;
    }

    @Data
    public static class UpdateRequest {
        @Email(message = "Invalid email format")
        private String email;

        private String phone;
        private String fullName;
        private String avatarUrl;
    }

    @Data
    public static class Response {
        private Long id;
        private String username;
        private String email;
        private String phone;
        private String fullName;
        private String avatarUrl;
        private String role;
        private User.UserStatus status;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
    }

    @Data
    public static class LoginRequest {
        @NotBlank(message = "Username is required")
        private String username;

        @NotBlank(message = "Password is required")
        private String password;
    }

    @Data
    public static class TokenResponse {
        private String accessToken;
        private String refreshToken;
        private Long expiresIn;
        private String tokenType = "Bearer";
        private UserDto.Response user;
    }
}
