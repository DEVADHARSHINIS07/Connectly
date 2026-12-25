
package com.connectly.connectly.repository;

import com.connectly.connectly.entity.MessageHiddenForUser;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MessageHiddenForUserRepository
        extends JpaRepository<MessageHiddenForUser, Long> {

    boolean existsByMessage_IdAndUser_Id(
            Long messageId,
            Long userId
    );
}
