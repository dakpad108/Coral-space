package com.coralspace.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
public class User {
    public enum Role { EXPLORER, BUILDER, MODERATOR, ADMIN }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank @Column(unique = true) private String username;
    @NotBlank @Email @Column(unique = true) private String email;
    @NotBlank private String password;
    private String avatarColor = "#ff6b4a";
    private String bio = "";

    @Enumerated(EnumType.STRING)
    private Role role = Role.EXPLORER;

    private boolean emailVerified = false;
    private boolean online = false;
    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime lastActive = LocalDateTime.now();
    private String otpCode;
    private LocalDateTime otpExpiry;

    public User() {}
    public static Builder builder() { return new Builder(); }
    public static class Builder {
        private String username, email, password, avatarColor = "#ff6b4a", bio = "";
        private Role role = Role.EXPLORER;
        private boolean emailVerified = false;
        public Builder username(String v)       { this.username = v; return this; }
        public Builder email(String v)          { this.email = v; return this; }
        public Builder password(String v)       { this.password = v; return this; }
        public Builder avatarColor(String v)    { this.avatarColor = v; return this; }
        public Builder bio(String v)            { this.bio = v; return this; }
        public Builder role(Role v)             { this.role = v; return this; }
        public Builder emailVerified(boolean v) { this.emailVerified = v; return this; }
        public User build() {
            User u = new User();
            u.username = username; u.email = email; u.password = password;
            u.avatarColor = avatarColor; u.bio = bio; u.role = role;
            u.emailVerified = emailVerified;
            return u;
        }
    }
    public Long getId()                        { return id; }
    public String getUsername()                { return username; }
    public void setUsername(String v)          { username = v; }
    public String getEmail()                   { return email; }
    public void setEmail(String v)             { email = v; }
    public String getPassword()                { return password; }
    public void setPassword(String v)          { password = v; }
    public String getAvatarColor()             { return avatarColor; }
    public void setAvatarColor(String v)       { avatarColor = v; }
    public String getBio()                     { return bio; }
    public void setBio(String v)               { bio = v; }
    public Role getRole()                      { return role; }
    public void setRole(Role v)                { role = v; }
    public boolean isEmailVerified()           { return emailVerified; }
    public void setEmailVerified(boolean v)    { emailVerified = v; }
    public boolean isOnline()                  { return online; }
    public void setOnline(boolean v)           { online = v; }
    public LocalDateTime getCreatedAt()        { return createdAt; }
    public LocalDateTime getLastActive()       { return lastActive; }
    public void setLastActive(LocalDateTime v) { lastActive = v; }
    public String getOtpCode()                 { return otpCode; }
    public void setOtpCode(String v)           { otpCode = v; }
    public LocalDateTime getOtpExpiry()        { return otpExpiry; }
    public void setOtpExpiry(LocalDateTime v)  { otpExpiry = v; }
}
