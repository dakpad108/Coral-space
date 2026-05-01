package com.coralspace.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class AuthDTOs {

    public static class RegisterRequest {
        @NotBlank @Size(min=3,max=20) private String username;
        @NotBlank @Email              private String email;
        @NotBlank @Size(min=6,max=40) private String password;
        public String getUsername() { return username; }
        public void setUsername(String v) { username = v; }
        public String getEmail()    { return email; }
        public void setEmail(String v) { email = v; }
        public String getPassword() { return password; }
        public void setPassword(String v) { password = v; }
    }

    public static class LoginRequest {
        @NotBlank private String username;
        @NotBlank private String password;
        public String getUsername() { return username; }
        public void setUsername(String v) { username = v; }
        public String getPassword() { return password; }
        public void setPassword(String v) { password = v; }
    }

    public static class OtpRequest {
        @NotBlank private String email;
        @NotBlank private String otp;
        public String getEmail() { return email; }
        public void setEmail(String v) { email = v; }
        public String getOtp()   { return otp; }
        public void setOtp(String v) { otp = v; }
    }

    public static class AuthResponse {
        private String token, username, email, avatarColor, role;
        private Long userId;
        private boolean emailVerified;

        public static Builder builder() { return new Builder(); }
        public static class Builder {
            private String token, username, email, avatarColor, role;
            private Long userId;
            private boolean emailVerified;
            public Builder token(String v)         { token = v; return this; }
            public Builder username(String v)      { username = v; return this; }
            public Builder email(String v)         { email = v; return this; }
            public Builder avatarColor(String v)   { avatarColor = v; return this; }
            public Builder role(String v)          { role = v; return this; }
            public Builder userId(Long v)          { userId = v; return this; }
            public Builder emailVerified(boolean v){ emailVerified = v; return this; }
            public AuthResponse build() {
                AuthResponse r = new AuthResponse();
                r.token=token; r.username=username; r.email=email;
                r.avatarColor=avatarColor; r.role=role;
                r.userId=userId; r.emailVerified=emailVerified;
                return r;
            }
        }
        public String getToken()         { return token; }
        public String getUsername()      { return username; }
        public String getEmail()         { return email; }
        public String getAvatarColor()   { return avatarColor; }
        public String getRole()          { return role; }
        public Long getUserId()          { return userId; }
        public boolean isEmailVerified() { return emailVerified; }
    }

    public static class MessageResponse {
        private String message;
        public MessageResponse() {}
        public MessageResponse(String m) { message = m; }
        public String getMessage() { return message; }
        public void setMessage(String v) { message = v; }
    }
}
