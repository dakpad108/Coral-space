package com.coralspace.controller;

import com.coralspace.model.AuthDTOs.*;
import com.coralspace.model.User;
import com.coralspace.security.JwtUtils;
import com.coralspace.service.OtpService;
import com.coralspace.service.UserRepository;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    @Autowired private AuthenticationManager authManager;
    @Autowired private UserRepository userRepo;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtUtils jwtUtils;
    @Autowired private OtpService otpService;

    private static final List<String> COLORS = List.of(
        "#ff6b4a","#4a9eff","#57f287","#fee75c","#9b59b6",
        "#e91e8c","#00b4d8","#f77f00","#2ecc71","#e74c3c"
    );

    @PostMapping("/register")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterRequest req) {
        if (userRepo.existsByUsername(req.getUsername()))
            return ResponseEntity.badRequest().body(new MessageResponse("Username already taken"));
        if (userRepo.existsByEmail(req.getEmail()))
            return ResponseEntity.badRequest().body(new MessageResponse("Email already registered"));

        String color = COLORS.get((int)(Math.random() * COLORS.size()));
        User user = User.builder()
                .username(req.getUsername())
                .email(req.getEmail())
                .password(encoder.encode(req.getPassword()))
                .avatarColor(color)
                .build();
        userRepo.save(user);

        String otp = otpService.generateAndSaveOtp(user);
        try {
            otpService.sendOtpEmail(user, otp);
        } catch (Exception e) {
            // Don't block registration if email fails — log and continue
        }

        return ResponseEntity.ok(new MessageResponse("Account created! Check your email for the 6-digit verification code."));
    }

    @PostMapping("/verify-otp")
    public ResponseEntity<?> verifyOtp(@RequestBody OtpRequest req) {
        return userRepo.findByEmail(req.getEmail()).map(user -> {
            if (user.isEmailVerified())
                return ResponseEntity.ok(buildAuthResponse(user));

            if (!otpService.verifyOtp(user, req.getOtp()))
                return ResponseEntity.badRequest().body((Object) new MessageResponse("Invalid or expired OTP. Try resending."));

            user.setEmailVerified(true);
            user.setOtpCode(null);
            user.setOtpExpiry(null);
            userRepo.save(user);
            return ResponseEntity.ok((Object) buildAuthResponse(user));
        }).orElse(ResponseEntity.badRequest().body(new MessageResponse("Email not found")));
    }

    @PostMapping("/resend-otp")
    public ResponseEntity<?> resendOtp(@RequestBody java.util.Map<String, String> body) {
        String email = body.get("email");
        return userRepo.findByEmail(email).map(user -> {
            if (user.isEmailVerified())
                return ResponseEntity.badRequest().body(new MessageResponse("Already verified"));
            String otp = otpService.generateAndSaveOtp(user);
            otpService.sendOtpEmail(user, otp);
            return ResponseEntity.ok(new MessageResponse("New OTP sent!"));
        }).orElse(ResponseEntity.badRequest().body(new MessageResponse("Email not found")));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest req) {
        try {
            authManager.authenticate(
                new UsernamePasswordAuthenticationToken(req.getUsername(), req.getPassword()));
            User user = userRepo.findByUsername(req.getUsername()).orElseThrow();

            if (!user.isEmailVerified())
                return ResponseEntity.status(403).body(
                    new MessageResponse("VERIFY_EMAIL:" + user.getEmail()));

            user.setOnline(true);
            userRepo.save(user);
            return ResponseEntity.ok(buildAuthResponse(user));
        } catch (BadCredentialsException e) {
            return ResponseEntity.status(401).body(new MessageResponse("Invalid username or password"));
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(@RequestHeader("Authorization") String auth) {
        if (auth != null && auth.startsWith("Bearer ")) {
            jwtUtils.getUsername(auth.substring(7));
            String username = jwtUtils.getUsername(auth.substring(7));
            userRepo.findByUsername(username).ifPresent(u -> {
                u.setOnline(false);
                userRepo.save(u);
            });
        }
        return ResponseEntity.ok(new MessageResponse("Logged out"));
    }

    @GetMapping("/me")
    public ResponseEntity<?> me(@RequestHeader("Authorization") String auth) {
        String username = jwtUtils.getUsername(auth.substring(7));
        return userRepo.findByUsername(username)
                .map(u -> ResponseEntity.ok((Object) buildAuthResponse(u)))
                .orElse(ResponseEntity.notFound().build());
    }

    private Object buildAuthResponse(User user) {
        String token = jwtUtils.generateToken(user.getUsername());
        return AuthResponse.builder()
                .token(token)
                .username(user.getUsername())
                .email(user.getEmail())
                .avatarColor(user.getAvatarColor())
                .role(user.getRole().name())
                .userId(user.getId())
                .emailVerified(user.isEmailVerified())
                .build();
    }
}
