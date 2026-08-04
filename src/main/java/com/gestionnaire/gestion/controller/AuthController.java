package com.gestionnaire.gestion.controller;

import com.gestionnaire.gestion.dto.LoginRequest;
import com.gestionnaire.gestion.dto.LoginResponse;
import com.gestionnaire.gestion.entity.User;
import com.gestionnaire.gestion.repository.UserRepository;
import com.gestionnaire.gestion.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;

    public AuthController(UserRepository userRepository, JwtService jwtService, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.passwordEncoder = passwordEncoder;
    }

    @PostMapping("/login")
    public LoginResponse login(@RequestBody LoginRequest request) {
        User user = userRepository.findByEmail(request.email())
                .orElseThrow(() -> new RuntimeException("Email ou mot de passe incorrect"));

        if (!passwordEncoder.matches(request.motDePasse(), user.getMotDePasse())) {
            throw new RuntimeException("Email ou mot de passe incorrect");
        }

        String token = jwtService.generateToken(user.getId(), user.getRole().name());

        return new LoginResponse(token, new LoginResponse.UserInfo(
                user.getId(), user.getNom(), user.getRole().name()
        ));
    }
}