package com.connectly.connectly.repository;
import com.connectly.connectly.entity.UserPrivacySettings;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface UserPrivacySettingsRepository extends JpaRepository<UserPrivacySettings,Long> { Optional<UserPrivacySettings> findByUser_Id(Long userId); }
