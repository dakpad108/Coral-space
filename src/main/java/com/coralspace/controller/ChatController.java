package com.coralspace.controller;

import com.coralspace.model.ChatMessage;
import com.coralspace.model.Reef;
import com.coralspace.model.User;
import com.coralspace.security.JwtUtils;
import com.coralspace.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.*;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    @Autowired private MessageRepository msgRepo;
    @Autowired private UserRepository userRepo;
    @Autowired private ReefRepository reefRepo;
    @Autowired private ReefService reefService;
    @Autowired private JwtUtils jwtUtils;
    @Autowired private SimpMessagingTemplate broker;

    @Value("${app.message.retention-days:30}") private int retentionDays;

    // ── REST: Reef channel history ──
    @GetMapping("/reef/{reefId}/{channel}")
    public ResponseEntity<?> history(@PathVariable Long reefId,
                                     @PathVariable String channel,
                                     @RequestHeader("Authorization") String auth) {
        User user = getUser(auth);
        return reefRepo.findById(reefId).map(reef -> {
            if (!reef.getMembers().contains(user) && user.getRole() != User.Role.ADMIN)
                return ResponseEntity.status(403).build();
            List<ChatMessage> msgs = msgRepo.findTop50ByReefAndChannelOrderByTimestampDesc(reef, channel);
            Collections.reverse(msgs);
            return ResponseEntity.ok((Object) msgs.stream().map(this::toDTO).collect(Collectors.toList()));
        }).orElse(ResponseEntity.notFound().build());
    }

    // ── REST: Send message via HTTP (fallback when WS auth fails) ──
    @PostMapping("/reef/{reefId}/{channel}")
    public ResponseEntity<?> sendRestMessage(@PathVariable Long reefId,
                                              @PathVariable String channel,
                                              @RequestHeader("Authorization") String auth,
                                              @RequestBody Map<String, String> body) {
        User sender = getUser(auth);
        Reef reef = reefRepo.findById(reefId).orElse(null);
        if (reef == null) return ResponseEntity.notFound().build();
        if (!reef.getMembers().contains(sender) && sender.getRole() != User.Role.ADMIN)
            return ResponseEntity.status(403).build();

        String content = body.get("content");
        if (content == null || content.isBlank())
            return ResponseEntity.badRequest().body(Map.of("message", "Empty message"));

        ChatMessage msg = new ChatMessage();
        msg.setContent(content);
        msg.setSender(sender);
        msg.setChannel(channel);
        msg.setReef(reef);
        msg.setTimestamp(LocalDateTime.now());
        msg.setExpiresAt(LocalDateTime.now().plusDays(retentionDays));
        msgRepo.save(msg);

        reefService.recordActivity(reef);
        sender.setLastActive(LocalDateTime.now());
        userRepo.save(sender);

        Map<String, Object> out = toDTO(msg);
        out.put("heatScore", reef.getHeatScore());

        // Broadcast to all WebSocket subscribers
        broker.convertAndSend("/topic/reef/" + reefId + "/" + channel, out);
        broker.convertAndSend("/topic/reef/" + reefId + "/heat",
                Map.of("heatScore", reef.getHeatScore()));

        return ResponseEntity.ok(out);
    }

    // ── REST: Send DM via HTTP ──
    @PostMapping("/dm/{recipientId}")
    public ResponseEntity<?> sendRestDm(@PathVariable Long recipientId,
                                         @RequestHeader("Authorization") String auth,
                                         @RequestBody Map<String, String> body) {
        User sender = getUser(auth);
        User recipient = userRepo.findById(recipientId).orElse(null);
        if (recipient == null) return ResponseEntity.notFound().build();

        String content = body.get("content");
        if (content == null || content.isBlank())
            return ResponseEntity.badRequest().build();

        ChatMessage msg = new ChatMessage();
        msg.setContent(content);
        msg.setSender(sender);
        msg.setDmRecipientId(recipientId);
        msg.setTimestamp(LocalDateTime.now());
        msg.setExpiresAt(LocalDateTime.now().plusDays(retentionDays));
        msgRepo.save(msg);

        Map<String, Object> out = toDTO(msg);
        broker.convertAndSend("/topic/dm/" + sender.getId() + "/" + recipientId, out);
        broker.convertAndSend("/topic/dm/" + recipientId + "/" + sender.getId(), out);

        return ResponseEntity.ok(out);
    }

    // ── REST: DM history ──
    @GetMapping("/dm/{userId}")
    public ResponseEntity<?> dmHistory(@PathVariable Long userId,
                                       @RequestHeader("Authorization") String auth) {
        User me = getUser(auth);
        List<ChatMessage> msgs = msgRepo.findDmHistory(me.getId(), userId);
        Collections.reverse(msgs);
        return ResponseEntity.ok(msgs.stream().map(this::toDTO).collect(Collectors.toList()));
    }

    // ── REST: All users ──
    @GetMapping("/users")
    public ResponseEntity<?> users(@RequestHeader("Authorization") String auth) {
        User me = getUser(auth);
        return ResponseEntity.ok(userRepo.findAll().stream()
                .filter(u -> !u.getId().equals(me.getId()))
                .map(u -> Map.of(
                    "id", u.getId(),
                    "username", u.getUsername(),
                    "avatarColor", u.getAvatarColor(),
                    "role", u.getRole().name(),
                    "online", u.isOnline(),
                    "bio", u.getBio() != null ? u.getBio() : ""
                )).collect(Collectors.toList()));
    }

    // ── WebSocket: Send reef channel message ──
    @MessageMapping("/reef/{reefId}/{channel}")
    public void sendReefMsg(@DestinationVariable Long reefId,
                            @DestinationVariable String channel,
                            @Payload Map<String, String> payload,
                            Principal principal) {
        if (principal == null) return;
        User sender = userRepo.findByUsername(principal.getName()).orElse(null);
        Reef reef = reefRepo.findById(reefId).orElse(null);
        if (sender == null || reef == null) return;
        if (!reef.getMembers().contains(sender) && sender.getRole() != User.Role.ADMIN) return;

        String content = payload.get("content");
        if (content == null || content.isBlank()) return;

        ChatMessage msg = new ChatMessage();
        msg.setContent(content);
        msg.setSender(sender);
        msg.setChannel(channel);
        msg.setReef(reef);
        msg.setTimestamp(LocalDateTime.now());
        msg.setExpiresAt(LocalDateTime.now().plusDays(retentionDays));
        msgRepo.save(msg);

        reefService.recordActivity(reef);
        sender.setLastActive(LocalDateTime.now());
        userRepo.save(sender);

        Map<String, Object> out = toDTO(msg);
        out.put("heatScore", reef.getHeatScore());
        broker.convertAndSend("/topic/reef/" + reefId + "/" + channel, out);
        broker.convertAndSend("/topic/reef/" + reefId + "/heat",
                Map.of("heatScore", reef.getHeatScore()));
    }

    // ── WebSocket: Send DM ──
    @MessageMapping("/dm/{recipientId}")
    public void sendDm(@DestinationVariable Long recipientId,
                       @Payload Map<String, String> payload,
                       Principal principal) {
        if (principal == null) return;
        User sender = userRepo.findByUsername(principal.getName()).orElse(null);
        if (sender == null) return;

        String content = payload.get("content");
        if (content == null || content.isBlank()) return;

        ChatMessage msg = new ChatMessage();
        msg.setContent(content);
        msg.setSender(sender);
        msg.setDmRecipientId(recipientId);
        msg.setTimestamp(LocalDateTime.now());
        msg.setExpiresAt(LocalDateTime.now().plusDays(retentionDays));
        msgRepo.save(msg);

        Map<String, Object> out = toDTO(msg);
        broker.convertAndSend("/topic/dm/" + sender.getId() + "/" + recipientId, out);
        broker.convertAndSend("/topic/dm/" + recipientId + "/" + sender.getId(), out);
    }

    // ── WebSocket: Join notification ──
    @MessageMapping("/reef/{reefId}/join")
    public void joinNotify(@DestinationVariable Long reefId, Principal principal) {
        if (principal == null) return;
        broker.convertAndSend("/topic/reef/" + reefId + "/events",
                Map.of("type", "JOIN", "username", principal.getName(),
                       "timestamp", LocalDateTime.now().toString()));
    }

    private User getUser(String auth) {
        return userRepo.findByUsername(jwtUtils.getUsername(auth.substring(7))).orElseThrow();
    }

    private Map<String, Object> toDTO(ChatMessage m) {
        Map<String, Object> d = new HashMap<>();
        d.put("id", m.getId());
        d.put("content", m.getContent());
        d.put("timestamp", m.getTimestamp().toString());
        d.put("channel", m.getChannel());
        d.put("dmRecipientId", m.getDmRecipientId());
        if (m.getSender() != null) {
            d.put("senderId", m.getSender().getId());
            d.put("senderUsername", m.getSender().getUsername());
            d.put("senderAvatarColor", m.getSender().getAvatarColor());
            d.put("senderRole", m.getSender().getRole().name());
        }
        return d;
    }
}
