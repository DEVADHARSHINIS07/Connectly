
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.Conversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ConversationRepository
        extends JpaRepository<Conversation, Long> {

}
