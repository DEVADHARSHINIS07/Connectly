package com.connectly.connectly.repository;

import com.connectly.connectly.entity.MessageRecipientReceipt;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MessageRecipientReceiptRepository extends JpaRepository<MessageRecipientReceipt, Long> {
    Optional<MessageRecipientReceipt> findByMessage_IdAndUser_Id(Long messageId, Long userId);
    List<MessageRecipientReceipt> findByMessage_Id(Long messageId);

    @Modifying
    @Query("delete from MessageRecipientReceipt r where r.user.id = :userId and r.message.conversation.id = :conversationId")
    void deleteByUserAndConversation(@Param("userId") Long userId,
                                     @Param("conversationId") Long conversationId);
}
