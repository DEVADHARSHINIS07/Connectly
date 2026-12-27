
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.Conversation;
import com.connectly.connectly.entity.ConversationMember;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ConversationMemberRepository
        extends JpaRepository<ConversationMember, Long> {

    List<ConversationMember> findByUser_Id(Long userId);

    List<ConversationMember> findByConversation_Id(Long conversationId);

    Optional<ConversationMember> findByConversation_IdAndUser_Id(
            Long conversationId, Long userId
    );

    // Only DIRECT (two-person) conversations grant access; legacy group rows are locked out.
    @Query("""
            SELECT COUNT(cm) > 0 FROM ConversationMember cm
            WHERE cm.conversation.id = :conversationId
              AND cm.user.id = :userId
              AND cm.conversation.type = 'DIRECT'
            """)
    boolean existsByConversation_IdAndUser_Id(
            @Param("conversationId") Long conversationId,
            @Param("userId") Long userId
    );

    @Query("""
        SELECT cm1.conversation
        FROM ConversationMember cm1
        JOIN ConversationMember cm2
        ON cm1.conversation.id = cm2.conversation.id
        WHERE cm1.user.id = :user1Id
        AND cm2.user.id = :user2Id
        AND cm1.conversation.type = 'DIRECT'
    """)
    List<Conversation> findSharedConversations(
            @Param("user1Id") Long user1Id,
            @Param("user2Id") Long user2Id
    );
}
