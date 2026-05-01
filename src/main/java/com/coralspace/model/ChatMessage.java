package com.coralspace.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "messages")
public class ChatMessage {
    public enum MessageType { CHAT, JOIN, LEAVE, SYSTEM, DM }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 2000)
    private String content;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "sender_id")
    private User sender;

    private String channel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reef_id")
    private Reef reef;

    private Long dmRecipientId;

    private LocalDateTime timestamp = LocalDateTime.now();
    private LocalDateTime expiresAt;

    @Transient private MessageType type;

    public ChatMessage() {}
    public Long getId()                        { return id; }
    public String getContent()                 { return content; }
    public void setContent(String v)           { content = v; }
    public User getSender()                    { return sender; }
    public void setSender(User v)              { sender = v; }
    public String getChannel()                 { return channel; }
    public void setChannel(String v)           { channel = v; }
    public Reef getReef()                      { return reef; }
    public void setReef(Reef v)                { reef = v; }
    public Long getDmRecipientId()             { return dmRecipientId; }
    public void setDmRecipientId(Long v)       { dmRecipientId = v; }
    public LocalDateTime getTimestamp()        { return timestamp; }
    public void setTimestamp(LocalDateTime v)  { timestamp = v; }
    public LocalDateTime getExpiresAt()        { return expiresAt; }
    public void setExpiresAt(LocalDateTime v)  { expiresAt = v; }
    public MessageType getType()               { return type; }
    public void setType(MessageType v)         { type = v; }
}
