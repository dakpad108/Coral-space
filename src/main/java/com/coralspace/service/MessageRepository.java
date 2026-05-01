package com.coralspace.service;

import com.coralspace.model.ChatMessage;
import com.coralspace.model.Reef;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

public interface MessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findTop50ByReefAndChannelOrderByTimestampDesc(Reef reef, String channel);

    @Query("SELECT m FROM ChatMessage m WHERE (m.sender.id = :uid AND m.dmRecipientId = :other) OR (m.sender.id = :other AND m.dmRecipientId = :uid) ORDER BY m.timestamp DESC")
    List<ChatMessage> findDmHistory(Long uid, Long other);

    @Modifying @Transactional
    @Query("DELETE FROM ChatMessage m WHERE m.expiresAt < :now")
    void deleteExpiredMessages(LocalDateTime now);

    @Query("SELECT COUNT(m) FROM ChatMessage m WHERE m.reef = :reef AND m.timestamp > :since")
    long countRecentMessages(Reef reef, LocalDateTime since);
}
