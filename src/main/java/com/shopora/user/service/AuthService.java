
package com.shopora.user.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.shopora.user.dto.AuthResponse;
import com.shopora.user.dto.LoginRequest;
import com.shopora.user.dto.RegisterRequest;
import com.shopora.user.dto.TokenValidationResponse;
import com.shopora.user.entity.Role;
import com.shopora.user.entity.User;
import com.shopora.user.repository.UserRepository;
import com.shopora.user.security.JwtService;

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

    public AuthResponse register(RegisterRequest request) {

        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException(
                    "An account with this email already exists"
            );
        }

        User user = new User();

        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPassword(
                passwordEncoder.encode(request.password())
        );
        user.setRole(Role.CUSTOMER);

        userRepository.save(user);

        return createAuthResponse(user);
    }

    public AuthResponse login(LoginRequest request) {

        User user = userRepository
                .findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() ->
                        new IllegalArgumentException("Invalid email or password")
                );

        if (!user.isEnabled() ||
                !passwordEncoder.matches(
                        request.password(),
                        user.getPassword()
                )) {
            throw new IllegalArgumentException(
                    "Invalid email or password"
                );
        }

        return createAuthResponse(user);
    }

    public TokenValidationResponse validateToken(String token) {

        String jwt = token != null && token.startsWith("Bearer ")
                ? token.substring(7)
                : token;

        if (jwt == null || jwt.isBlank() || !jwtService.isTokenValid(jwt)) {
            return new TokenValidationResponse(false, null, null, null);
        }

        return new TokenValidationResponse(
                true,
                jwtService.extractUserId(jwt),
                jwtService.extractEmail(jwt),
                jwtService.extractRole(jwt)
        );
    }

    private AuthResponse createAuthResponse(User user) {

        String accessToken =
                jwtService.generateAccessToken(user);

        // Refresh token persistence and rotation are added in
        // the next implementation step.
        String refreshToken = null;

        return AuthResponse.from(
                accessToken,
                refreshToken,
                jwtService.getAccessExpiration() / 1000,
                user
        );
    }
}
