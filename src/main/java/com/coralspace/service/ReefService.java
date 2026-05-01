package com.coralspace.service;

import com.coralspace.model.ChatMessage;
import com.coralspace.model.Reef;
import com.coralspace.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
public class ReefService {
    private static final Logger log = LoggerFactory.getLogger(ReefService.class);
    private static final String CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final Random random = new Random();

    @Autowired private ReefRepository reefRepository;
    @Autowired private MessageRepository messageRepository;
    @Autowired private UserRepository userRepository;

    @Value("${app.message.retention-days:30}") private int retentionDays;

    public String generateJoinCode() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            if (i == 4) sb.append('-');
            sb.append(CHARS.charAt(random.nextInt(CHARS.length())));
        }
        return sb.toString();
    }

    @Transactional
    public Reef createReef(String name, String description, String emoji,
                           String bannerColor, boolean isPublic, User owner) {
        Reef reef = new Reef();
        reef.setName(name);
        reef.setDescription(description);
        reef.setIconEmoji(emoji != null ? emoji : "🪸");
        reef.setBannerColor(bannerColor != null ? bannerColor : "#ff6b4a");
        reef.setPublic(isPublic);
        reef.setOwner(owner);
        reef.setJoinCode(generateUniqueCode());
        reef.getMembers().add(owner);
        return reefRepository.save(reef);
    }

    @Transactional
    public Optional<Reef> joinByCode(String code, User user) {
        Optional<Reef> opt = reefRepository.findByJoinCode(code.toUpperCase().replace(" ", ""));
        opt.ifPresent(reef -> {
            reef.getMembers().add(user);
            reefRepository.save(reef);
        });
        return opt;
    }

    public List<Reef> getUserReefs(User user) {
        return reefRepository.findByMember(user);
    }

    // Called every time a message is sent — updates heat score
    @Transactional
    public void recordActivity(Reef reef) {
        reef.incrementMessages();
        long recentMsgs = messageRepository.countRecentMessages(reef,
                LocalDateTime.now().minusHours(1));
        // Heat score: 0-100 based on messages in last hour (capped at 20)
        double heat = Math.min(100.0, recentMsgs * 5.0);
        reef.setHeatScore(heat);
        reefRepository.save(reef);
    }

    // Runs daily at 3am — delete messages older than 30 days
    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void cleanupExpiredMessages() {
        messageRepository.deleteExpiredMessages(LocalDateTime.now());
        log.info("Expired messages cleaned up");
    }

    // Decay heat scores every hour
    @Scheduled(fixedRate = 3600000)
    @Transactional
    public void decayHeatScores() {
        List<Reef> reefs = reefRepository.findAll();
        for (Reef reef : reefs) {
            double decayed = reef.getHeatScore() * 0.85; // 15% decay per hour
            reef.setHeatScore(decayed);
            reefRepository.save(reef);
        }
    }

    private String generateUniqueCode() {
        String code;
        do { code = generateJoinCode(); }
        while (reefRepository.findByJoinCode(code).isPresent());
        return code;
    }

    public List<Reef> getAllReefs() {
        return reefRepository.findAll();
    }
}
