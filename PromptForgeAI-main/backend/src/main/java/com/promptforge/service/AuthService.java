package com.promptforge.service;

import com.promptforge.dto.AuthDtos.AuthResponse;
import com.promptforge.dto.AuthDtos.LoginRequest;
import com.promptforge.dto.AuthDtos.RegisterRequest;
import com.promptforge.entity.User;
import com.promptforge.exception.ApiException;
import com.promptforge.repository.UserRepository;
import com.promptforge.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflict("Email already registered");
        }
        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(request.password()))
                .displayName(request.displayName().trim())
                .role(User.Role.USER)
                .enabled(true)
                .build();
        user = userRepository.save(user);
        return AuthResponse.of(jwtService.generateToken(user.getId(), user.getEmail(), user.getRole().name()), user);
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        User user = userRepository.findByEmail(request.email().trim().toLowerCase())
                .orElseThrow(() -> ApiException.badRequest("Invalid email or password"));
        if (!user.isEnabled()) {
            throw ApiException.forbidden("Account disabled");
        }
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw ApiException.badRequest("Invalid email or password");
        }
        return AuthResponse.of(jwtService.generateToken(user.getId(), user.getEmail(), user.getRole().name()), user);
    }

    @Transactional(readOnly = true)
    public AuthResponse me(User user) {
        return AuthResponse.of(jwtService.generateToken(user.getId(), user.getEmail(), user.getRole().name()), user);
    }
}
