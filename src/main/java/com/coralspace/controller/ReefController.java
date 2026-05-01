package com.coralspace.controller;

import com.coralspace.model.Reef;
import com.coralspace.model.User;
import com.coralspace.security.JwtUtils;
import com.coralspace.service.ReefRepository;
import com.coralspace.service.ReefService;
import com.coralspace.service.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/reefs")
public class ReefController {
    @Autowired private ReefService reefService;
    @Autowired private ReefRepository reefRepo;
    @Autowired private UserRepository userRepo;
    @Autowired private JwtUtils jwtUtils;

    @GetMapping("/my")
    public ResponseEntity<?> myReefs(@RequestHeader("Authorization") String auth) {
        User user = getUser(auth);
        return ResponseEntity.ok(reefService.getUserReefs(user).stream()
                .map(r -> toDTO(r, user)).collect(Collectors.toList()));
    }

    @GetMapping("/public")
    public ResponseEntity<?> publicReefs(@RequestHeader("Authorization") String auth) {
        User user = getUser(auth);
        return ResponseEntity.ok(reefRepo.findByIsPublicTrue().stream()
                .map(r -> toDTO(r, user)).collect(Collectors.toList()));
    }

    @PostMapping("/create")
    public ResponseEntity<?> create(@RequestHeader("Authorization") String auth,
                                    @RequestBody Map<String, Object> body) {
        User user = getUser(auth);
        String name = (String) body.get("name");
        if (name == null || name.isBlank())
            return ResponseEntity.badRequest().body(Map.of("message", "Name required"));
        if (reefRepo.existsByName(name))
            return ResponseEntity.badRequest().body(Map.of("message", "Reef name already taken"));

        Reef reef = reefService.createReef(
                name,
                (String) body.getOrDefault("description", ""),
                (String) body.getOrDefault("emoji", "🪸"),
                (String) body.getOrDefault("bannerColor", "#ff6b4a"),
                Boolean.TRUE.equals(body.get("isPublic")),
                user
        );
        return ResponseEntity.ok(toDTO(reef, user));
    }

    @PostMapping("/join")
    public ResponseEntity<?> join(@RequestHeader("Authorization") String auth,
                                  @RequestBody Map<String, String> body) {
        User user = getUser(auth);
        String code = body.get("code");
        if (code == null || code.isBlank())
            return ResponseEntity.badRequest().body(Map.of("message", "Code required"));

        return reefService.joinByCode(code, user)
                .map(reef -> ResponseEntity.ok((Object) toDTO(reef, user)))
                .orElse(ResponseEntity.badRequest().body(Map.of("message", "Invalid join code")));
    }

    @GetMapping("/{id}/channels")
    public ResponseEntity<?> channels(@PathVariable Long id,
                                      @RequestHeader("Authorization") String auth) {
        User user = getUser(auth);
        return reefRepo.findById(id).map(reef -> {
            if (!reef.getMembers().contains(user) && user.getRole() != User.Role.ADMIN)
                return ResponseEntity.status(403).build();
            // Default channels for every reef
            List<Map<String, Object>> channels = List.of(
                Map.of("name", "general", "description", "General conversation"),
                Map.of("name", "announcements", "description", "Important updates"),
                Map.of("name", "off-topic", "description", "Anything goes")
            );
            return ResponseEntity.ok((Object) channels);
        }).orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/members")
    public ResponseEntity<?> members(@PathVariable Long id,
                                     @RequestHeader("Authorization") String auth) {
        return reefRepo.findById(id).map(reef ->
            ResponseEntity.ok(reef.getMembers().stream()
                .map(m -> Map.of(
                    "id", m.getId(),
                    "username", m.getUsername(),
                    "avatarColor", m.getAvatarColor(),
                    "role", m.getRole().name(),
                    "online", m.isOnline()
                )).collect(Collectors.toList()))
        ).orElse(ResponseEntity.notFound().build());
    }

    // Admin: list all reefs
    @GetMapping("/admin/all")
    public ResponseEntity<?> allReefs(@RequestHeader("Authorization") String auth) {
        User user = getUser(auth);
        if (user.getRole() != User.Role.ADMIN)
            return ResponseEntity.status(403).body(Map.of("message", "Admin only"));
        return ResponseEntity.ok(reefService.getAllReefs().stream()
                .map(r -> toDTO(r, user)).collect(Collectors.toList()));
    }

    private User getUser(String auth) {
        String username = jwtUtils.getUsername(auth.substring(7));
        return userRepo.findByUsername(username).orElseThrow();
    }

    private Map<String, Object> toDTO(Reef r, User currentUser) {
        Map<String, Object> dto = new HashMap<>();
        dto.put("id", r.getId());
        dto.put("name", r.getName());
        dto.put("description", r.getDescription());
        dto.put("iconEmoji", r.getIconEmoji());
        dto.put("bannerColor", r.getBannerColor());
        dto.put("joinCode", r.getJoinCode());
        dto.put("memberCount", r.getMembers().size());
        dto.put("heatScore", r.getHeatScore());
        dto.put("totalMessages", r.getTotalMessages());
        dto.put("isPublic", r.isPublic());
        dto.put("isMember", r.getMembers().contains(currentUser));
        dto.put("isOwner", r.getOwner() != null && r.getOwner().getId().equals(currentUser.getId()));
        if (r.getOwner() != null)
            dto.put("ownerUsername", r.getOwner().getUsername());
        return dto;
    }
}
