package com.connectly.connectly.repository;
import com.connectly.connectly.entity.NotificationPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface NotificationPreferenceRepository extends JpaRepository<NotificationPreference,Long> { Optional<NotificationPreference> findByUser_Id(Long userId); }
