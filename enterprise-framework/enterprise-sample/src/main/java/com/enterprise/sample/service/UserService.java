package com.enterprise.sample.service;

import com.enterprise.common.dto.PageResult;
import com.enterprise.common.dto.ResultCode;
import com.enterprise.common.exception.BusinessException;
import com.enterprise.common.exception.ResourceNotFoundException;
import com.enterprise.message.config.KafkaAutoConfiguration;
import com.enterprise.message.producer.EventPublisher;
import com.enterprise.sample.dto.UserDto;
import com.enterprise.sample.entity.User;
import com.enterprise.sample.repository.UserRepository;
import com.enterprise.security.jwt.JwtProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * User service with caching and event publishing.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final EventPublisher eventPublisher;

    @Transactional
    public UserDto.Response createUser(UserDto.CreateRequest req) {
        if (userRepository.existsByUsernameAndDeletedFalse(req.getUsername())) {
            throw new BusinessException(ResultCode.DATA_DUPLICATE, "Username already taken: " + req.getUsername());
        }
        if (userRepository.existsByEmailAndDeletedFalse(req.getEmail())) {
            throw new BusinessException(ResultCode.DATA_DUPLICATE, "Email already registered: " + req.getEmail());
        }

        User user = User.builder()
                .username(req.getUsername())
                .password(passwordEncoder.encode(req.getPassword()))
                .email(req.getEmail())
                .phone(req.getPhone())
                .fullName(req.getFullName())
                .build();

        user = userRepository.save(user);
        log.info("User created: id={} username={}", user.getId(), user.getUsername());

        // Publish domain event asynchronously
        eventPublisher.publishAsync(
                KafkaAutoConfiguration.TOPIC_USER_EVENTS,
                String.valueOf(user.getId()),
                Map.of("event", "USER_CREATED", "userId", user.getId(), "username", user.getUsername())
        );

        return toResponse(user);
    }

    public UserDto.TokenResponse login(UserDto.LoginRequest req) {
        User user = userRepository.findByUsernameAndDeletedFalse(req.getUsername())
                .orElseThrow(() -> new BusinessException(ResultCode.UNAUTHORIZED, "Invalid credentials"));

        if (!passwordEncoder.matches(req.getPassword(), user.getPassword())) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "Invalid credentials");
        }

        if (user.getStatus() != User.UserStatus.ACTIVE) {
            throw new BusinessException(ResultCode.ACCOUNT_DISABLED);
        }

        String accessToken  = jwtProvider.generateAccessToken(user.getId(), user.getUsername(), List.of(user.getRole()));
        String refreshToken = jwtProvider.generateRefreshToken(user.getId());

        UserDto.TokenResponse resp = new UserDto.TokenResponse();
        resp.setAccessToken(accessToken);
        resp.setRefreshToken(refreshToken);
        resp.setExpiresIn(jwtProvider.getAccessTtlSeconds());
        resp.setUser(toResponse(user));
        return resp;
    }

    @Cacheable(value = "user", key = "#id", unless = "#result == null")
    public UserDto.Response getUserById(Long id) {
        return userRepository.findByIdAndDeletedFalse(id)
                .map(this::toResponse)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));
    }

    @CacheEvict(value = "user", key = "#id")
    @Transactional
    public UserDto.Response updateUser(Long id, UserDto.UpdateRequest req) {
        User user = userRepository.findByIdAndDeletedFalse(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", id));

        if (req.getEmail() != null) {
            if (userRepository.existsByEmailAndDeletedFalse(req.getEmail())
                    && !req.getEmail().equals(user.getEmail())) {
                throw new BusinessException(ResultCode.DATA_DUPLICATE, "Email already in use");
            }
            user.setEmail(req.getEmail());
        }
        if (req.getPhone() != null)     user.setPhone(req.getPhone());
        if (req.getFullName() != null)  user.setFullName(req.getFullName());
        if (req.getAvatarUrl() != null) user.setAvatarUrl(req.getAvatarUrl());

        user = userRepository.save(user);
        log.info("User updated: id={}", id);
        return toResponse(user);
    }

    @CacheEvict(value = "user", key = "#id")
    @Transactional
    public void deleteUser(Long id, String operator) {
        if (!userRepository.existsById(id)) {
            throw new ResourceNotFoundException("User", id);
        }
        userRepository.softDeleteById(id, operator);
        log.info("User soft-deleted: id={} by={}", id, operator);
    }

    public PageResult<UserDto.Response> listUsers(int page, int size, String keyword) {
        var pageable = PageRequest.of(page - 1, size, Sort.by("createdAt").descending());
        var result = (keyword != null && !keyword.isBlank())
                ? userRepository.searchByKeyword(keyword, pageable)
                : userRepository.findAllByDeletedFalse(pageable);

        return PageResult.of(
                result.getContent().stream().map(this::toResponse).toList(),
                result.getTotalElements(),
                page,
                size
        );
    }

    private UserDto.Response toResponse(User user) {
        UserDto.Response resp = new UserDto.Response();
        resp.setId(user.getId());
        resp.setUsername(user.getUsername());
        resp.setEmail(user.getEmail());
        resp.setPhone(user.getPhone());
        resp.setFullName(user.getFullName());
        resp.setAvatarUrl(user.getAvatarUrl());
        resp.setRole(user.getRole());
        resp.setStatus(user.getStatus());
        resp.setCreatedAt(user.getCreatedAt());
        resp.setUpdatedAt(user.getUpdatedAt());
        return resp;
    }
}
