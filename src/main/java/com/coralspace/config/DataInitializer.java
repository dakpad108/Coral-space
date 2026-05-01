package com.coralspace.config;

import com.coralspace.model.Reef;
import com.coralspace.model.User;
import com.coralspace.service.ReefRepository;
import com.coralspace.service.ReefService;
import com.coralspace.service.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class DataInitializer implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Autowired private UserRepository userRepo;
    @Autowired private ReefService reefService;
    @Autowired private ReefRepository reefRepo;
    @Autowired private PasswordEncoder encoder;

    @Value("${app.admin.username:admin}")   private String adminUsername;
    @Value("${app.admin.password:CoralAdmin2024!}") private String adminPassword;
    @Value("${app.admin.email:admin@coralspace.app}") private String adminEmail;

    @Override
    public void run(String... args) {
        // Create admin if not exists
        if (!userRepo.existsByUsername(adminUsername)) {
            User admin = User.builder()
                    .username(adminUsername)
                    .email(adminEmail)
                    .password(encoder.encode(adminPassword))
                    .avatarColor("#ff6b4a")
                    .role(User.Role.ADMIN)
                    .emailVerified(true)
                    .build();
            userRepo.save(admin);
            log.info("✅ Admin account created: {}", adminUsername);

            // Create default public reefs
            createDefaultReef(admin, "Welcome Reef", "The starting point for all Coral Space explorers.", "🌊", "#0099ff", true);
            createDefaultReef(admin, "Builders Hub",  "Build tools, share projects, collaborate.", "🔨", "#57f287", true);
            createDefaultReef(admin, "Deep Talk",     "Meaningful conversations, no noise.", "🌌", "#9b59b6", true);
        }
    }

    private void createDefaultReef(User owner, String name, String desc, String emoji, String color, boolean pub) {
        if (!reefRepo.existsByName(name)) {
            reefService.createReef(name, desc, emoji, color, pub, owner);
            log.info("🪸 Default reef created: {}", name);
        }
    }
}
