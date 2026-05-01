package com.coralspace.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "reefs")
public class Reef {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String name;
    private String description = "";
    private String iconEmoji = "🪸";
    private String bannerColor = "#ff6b4a";

    @Column(unique = true, nullable = false)
    private String joinCode;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "owner_id")
    private User owner;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "reef_members",
        joinColumns = @JoinColumn(name = "reef_id"),
        inverseJoinColumns = @JoinColumn(name = "user_id"))
    private Set<User> members = new HashSet<>();

    private LocalDateTime createdAt = LocalDateTime.now();
    private double heatScore = 0.0;
    private int totalMessages = 0;
    private boolean isPublic = false;

    public Reef() {}
    public Long getId()                      { return id; }
    public String getName()                  { return name; }
    public void setName(String v)            { name = v; }
    public String getDescription()           { return description; }
    public void setDescription(String v)     { description = v; }
    public String getIconEmoji()             { return iconEmoji; }
    public void setIconEmoji(String v)       { iconEmoji = v; }
    public String getBannerColor()           { return bannerColor; }
    public void setBannerColor(String v)     { bannerColor = v; }
    public String getJoinCode()              { return joinCode; }
    public void setJoinCode(String v)        { joinCode = v; }
    public User getOwner()                   { return owner; }
    public void setOwner(User v)             { owner = v; }
    public Set<User> getMembers()            { return members; }
    public void setMembers(Set<User> v)      { members = v; }
    public LocalDateTime getCreatedAt()      { return createdAt; }
    public double getHeatScore()             { return heatScore; }
    public void setHeatScore(double v)       { heatScore = v; }
    public int getTotalMessages()            { return totalMessages; }
    public void setTotalMessages(int v)      { totalMessages = v; }
    public void incrementMessages()          { totalMessages++; }
    public boolean isPublic()               { return isPublic; }
    public void setPublic(boolean v)         { isPublic = v; }
}
