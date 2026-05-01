# 🪸 Coral Space

> *"Because the internet forgot how to feel human."*

A living, breathing community platform. Not a Discord clone — a digital reef ecosystem where conversations grow, communities thrive, and every user contributes to something bigger.

---

## ✨ Features

| Feature | Details |
|---|---|
| 🔐 Auth | Register → OTP email verify → JWT login |
| 🪸 Reefs | Create communities with emoji, color, join codes |
| 🌊 Living Reef UI | Channels glow & pulse based on real activity |
| 👥 Roles | Explorer · Builder · Moderator · Admin |
| 💬 Real-time chat | WebSocket (STOMP) per reef channel |
| 📩 Direct Messages | Private 1-on-1 chat |
| 🔗 Join Codes | Spotify-style `XXXX-XXXX` codes |
| 🛡️ Admin | One admin account sees all reefs |
| 🗄️ PostgreSQL | Messages stored 30 days, then auto-deleted |
| 🚀 Railway-ready | One env var swap to go live |

---

## 🚀 Quick Start (Local)

### Requirements
- Java 17+
- Maven 3.8+

### 1. Configure Gmail (for OTP emails)

1. Go to https://myaccount.google.com/security → enable **2-Step Verification**
2. Go to https://myaccount.google.com/apppasswords
3. Generate an App Password → copy the 16-char code

Edit `src/main/resources/application.properties`:
```properties
spring.mail.username=your@gmail.com
spring.mail.password=xxxx xxxx xxxx xxxx
```

### 2. Run
```bash
cd coral-space
mvn spring-boot:run
```

Open: **http://localhost:8080**

### 3. Admin Login
```
Username: admin
Password: CoralAdmin2024!
```
*(Change these in application.properties before deploying!)*

---

## 🗄️ Switch to PostgreSQL (Production)

In `application.properties`, replace the datasource lines with:
```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/coralspace
spring.datasource.username=postgres
spring.datasource.password=yourpassword
spring.datasource.driver-class-name=org.postgresql.Driver
spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect
```

---

## 🚂 Deploy on Railway (Free)

### Step 1 — Push to GitHub
```bash
cd coral-space
git init
git add .
git commit -m "🪸 Coral Space initial commit"
# Create repo on github.com/new then:
git remote add origin https://github.com/YOUR_USERNAME/coral-space.git
git push -u origin main
```

### Step 2 — Create Railway project
1. Go to https://railway.app → **New Project → Deploy from GitHub**
2. Select your repo
3. Add a **PostgreSQL** plugin inside Railway

### Step 3 — Set environment variables in Railway
```
DATABASE_URL        = (Railway auto-fills from PostgreSQL plugin)
GMAIL_USERNAME      = your@gmail.com
GMAIL_APP_PASSWORD  = your-16-char-app-password
JWT_SECRET          = (any long random string, 40+ chars)
ADMIN_USERNAME      = admin
ADMIN_PASSWORD      = YourStrongPassword123!
ADMIN_EMAIL         = admin@yourdomain.com
APP_BASE_URL        = https://your-app.up.railway.app
```

### Step 4 — Deploy
Railway builds automatically. Your app will be live at:
```
https://your-app-name.up.railway.app
```

---

## 🏗️ Project Structure

```
coral-space/
├── pom.xml
└── src/main/
    ├── java/com/coralspace/
    │   ├── CoralSpaceApplication.java     ← Entry point
    │   ├── config/
    │   │   ├── SecurityConfig.java        ← JWT + Spring Security
    │   │   ├── WebSocketConfig.java       ← STOMP WebSocket
    │   │   └── DataInitializer.java       ← Seeds admin + default reefs
    │   ├── controller/
    │   │   ├── AuthController.java        ← Register/Login/OTP/Logout
    │   │   ├── ReefController.java        ← Create/Join/List reefs
    │   │   └── ChatController.java        ← Messages + WebSocket
    │   ├── model/
    │   │   ├── User.java                  ← User entity + Role enum
    │   │   ├── Reef.java                  ← Community entity + join code
    │   │   ├── ChatMessage.java           ← Message entity (reef + DM)
    │   │   └── AuthDTOs.java              ← Request/response DTOs
    │   ├── security/
    │   │   ├── JwtUtils.java
    │   │   ├── JwtAuthFilter.java
    │   │   └── UserDetailsServiceImpl.java
    │   └── service/
    │       ├── UserRepository.java
    │       ├── ReefRepository.java
    │       ├── MessageRepository.java
    │       ├── ReefService.java           ← Heat scores, cleanup, join codes
    │       └── OtpService.java            ← Gmail OTP emails
    └── resources/
        ├── application.properties
        └── static/
            ├── index.html                 ← Single page app
            ├── css/coral.css              ← Living reef dark theme
            └── js/coral.js                ← Full frontend logic
```

---

## 🌊 API Endpoints

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| POST | /api/auth/register | No | Create account → sends OTP |
| POST | /api/auth/verify-otp | No | Verify email with OTP |
| POST | /api/auth/resend-otp | No | Resend OTP |
| POST | /api/auth/login | No | Login → JWT |
| POST | /api/auth/logout | Yes | Logout |
| GET | /api/reefs/my | Yes | My reefs |
| GET | /api/reefs/public | Yes | Public reefs |
| POST | /api/reefs/create | Yes | Create reef |
| POST | /api/reefs/join | Yes | Join by code |
| GET | /api/reefs/{id}/members | Yes | Reef members |
| GET | /api/chat/reef/{id}/{channel} | Yes | Message history |
| GET | /api/chat/dm/{userId} | Yes | DM history |
| GET | /api/chat/users | Yes | All users |
| GET | /api/reefs/admin/all | Admin | All reefs |
| WS | /ws (STOMP) | Yes | Real-time |

---

## 🎨 Brand

> **Coral Space** — *Your space grows as you do.*
>
> A calmer internet. No noise. Just real connections.
> Everyone has a role. Every role matters.
