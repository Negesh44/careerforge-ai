package com.careerforge.backend.service;

import com.careerforge.backend.dto.AuthResponse;
import com.careerforge.backend.dto.LoginRequest;
import com.careerforge.backend.dto.MessageResponse;
import com.careerforge.backend.dto.RegisterRequest;
import com.careerforge.backend.dto.UserResponse;
import com.careerforge.backend.entity.User;
import com.careerforge.backend.exception.DuplicateEmailException;
import com.careerforge.backend.exception.InvalidCredentialsException;
import com.careerforge.backend.repository.UserRepository;
import com.careerforge.backend.security.JwtService;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
        UserRepository userRepository,
        PasswordEncoder passwordEncoder,
        JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public MessageResponse register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new DuplicateEmailException("Email already registered");
        }

        User user = User.builder()
            .name(request.getName().trim())
            .email(normalizedEmail)
            .passwordHash(passwordEncoder.encode(request.getPassword()))
            .build();

        userRepository.save(user);
        return new MessageResponse("Registration successful");
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = normalizeEmail(request.getEmail());
        User user = userRepository.findByEmail(normalizedEmail)
            .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        String token = jwtService.generateToken(user);
        return AuthResponse.builder()
            .token(token)
            .user(toUserResponse(user))
            .build();
    }

    public UserResponse toUserResponse(User user) {
        return UserResponse.builder()
            .id(user.getId())
            .name(user.getName())
            .email(user.getEmail())
            .build();
    }

    public MessageResponse logout() {
        // Authentication is stateless JWT; the client must discard the stored token on logout.
        return new MessageResponse("Logout successful");
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
