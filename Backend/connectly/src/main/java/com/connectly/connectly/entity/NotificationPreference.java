package com.connectly.connectly.entity;

import jakarta.persistence.*;

@Entity
@Table(name="notification_preferences")
public class NotificationPreference {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @OneToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id", nullable=false, unique=true) private User user;
 @Column(nullable=false) private boolean messageNotifications=true;
 @Column(nullable=false) private boolean browserNotifications=true;
 @Column(nullable=false) private boolean soundEnabled=true;
 public Long getId(){return id;} public User getUser(){return user;} public void setUser(User u){user=u;} public boolean isMessageNotifications(){return messageNotifications;} public void setMessageNotifications(boolean v){messageNotifications=v;} public boolean isBrowserNotifications(){return browserNotifications;} public void setBrowserNotifications(boolean v){browserNotifications=v;} public boolean isSoundEnabled(){return soundEnabled;} public void setSoundEnabled(boolean v){soundEnabled=v;}
}
