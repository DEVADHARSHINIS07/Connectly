package com.connectly.connectly.repository;

import com.connectly.connectly.entity.ConversationUserSetting;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ConversationUserSettingRepository extends JpaRepository<ConversationUserSetting, Long> {
    Optional<ConversationUserSetting> findByConversation_IdAndUser_Id(Long conversationId, Long userId);
    List<ConversationUserSetting> findByUser_Id(Long userId);
}
