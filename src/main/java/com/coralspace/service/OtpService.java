package com.coralspace.service;

import com.coralspace.model.User;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import jakarta.mail.internet.MimeMessage;
import java.security.SecureRandom;
import java.time.LocalDateTime;

@Service
public class OtpService {
    private static final Logger log = LoggerFactory.getLogger(OtpService.class);
    private final SecureRandom random = new SecureRandom();

    @Autowired private JavaMailSender mailSender;
    @Autowired private UserRepository userRepository;

    @Value("${app.otp.expiry-minutes:10}") private int expiryMinutes;
    @Value("${spring.mail.username}") private String fromEmail;

    public String generateAndSaveOtp(User user) {
        String otp = String.format("%06d", random.nextInt(999999));
        user.setOtpCode(otp);
        user.setOtpExpiry(LocalDateTime.now().plusMinutes(expiryMinutes));
        userRepository.save(user);
        return otp;
    }

    public void sendOtpEmail(User user, String otp) {
        try {
            MimeMessage msg = mailSender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(msg, true, "UTF-8");
            h.setFrom(fromEmail);
            h.setTo(user.getEmail());
            h.setSubject("🪸 Your Coral Space verification code");
            h.setText(buildHtml(user.getUsername(), otp), true);
            mailSender.send(msg);
            log.info("OTP sent to {}", user.getEmail());
        } catch (Exception e) {
            log.error("OTP email failed: {}", e.getMessage());
            throw new RuntimeException("Could not send verification email. Check Gmail config.");
        }
    }

    public boolean verifyOtp(User user, String otp) {
        if (user.getOtpCode() == null) return false;
        if (LocalDateTime.now().isAfter(user.getOtpExpiry())) return false;
        return user.getOtpCode().equals(otp.trim());
    }

    private String buildHtml(String username, String otp) {
        return """
        <!DOCTYPE html><html><head><meta charset="UTF-8">
        <style>
          body{margin:0;padding:0;background:#050a0e;font-family:'Segoe UI',sans-serif;}
          .wrap{max-width:480px;margin:40px auto;background:#0d1f2d;border-radius:20px;
                overflow:hidden;border:1px solid rgba(255,107,74,0.25);
                box-shadow:0 0 60px rgba(255,107,74,0.08);}
          .header{background:linear-gradient(135deg,#0d1f2d,#1a0a00);
                   padding:40px;text-align:center;position:relative;}
          .reef-emoji{font-size:52px;display:block;margin-bottom:10px;
                       filter:drop-shadow(0 0 20px rgba(255,107,74,0.6));}
          .brand{color:#ff6b4a;font-size:28px;font-weight:700;letter-spacing:-0.5px;}
          .tagline{color:rgba(255,107,74,0.6);font-size:12px;margin-top:4px;}
          .body{padding:36px 40px;}
          h2{color:#e6edf3;font-size:18px;margin:0 0 8px;font-weight:600;}
          p{color:#8b949e;font-size:14px;line-height:1.6;margin:0 0 24px;}
          .otp-box{background:#050a0e;border:2px solid rgba(255,107,74,0.4);
                    border-radius:16px;padding:28px;text-align:center;margin:24px 0;
                    box-shadow:0 0 30px rgba(255,107,74,0.05) inset;}
          .otp{font-size:48px;font-weight:700;letter-spacing:14px;color:#ff6b4a;
                font-family:'Courier New',monospace;
                text-shadow:0 0 20px rgba(255,107,74,0.4);}
          .expires{color:#484f58;font-size:12px;margin-top:10px;}
          .footer{padding:20px 40px;border-top:1px solid rgba(255,255,255,0.05);
                   text-align:center;}
          .footer p{color:#484f58;font-size:11px;margin:0;}
        </style></head><body>
          <div class="wrap">
            <div class="header">
              <span class="reef-emoji">🪸</span>
              <div class="brand">Coral Space</div>
              <div class="tagline">Your space grows as you do.</div>
            </div>
            <div class="body">
              <h2>Hey %s, welcome to the reef 🌊</h2>
              <p>Use the code below to verify your email and start building your community.
                 Your reef is waiting.</p>
              <div class="otp-box">
                <div class="otp">%s</div>
                <div class="expires">⏱ Expires in 10 minutes</div>
              </div>
              <p style="font-size:13px;">Didn't create an account? You can safely ignore this email.</p>
            </div>
            <div class="footer">
              <p>🪸 Coral Space — A calmer internet.</p>
            </div>
          </div>
        </body></html>
        """.formatted(username, otp);
    }
}
