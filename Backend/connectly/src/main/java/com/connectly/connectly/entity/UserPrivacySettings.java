package com.connectly.connectly.entity;

import jakarta.persistence.*;

@Entity
@Table(name="user_privacy_settings")
public class UserPrivacySettings {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @OneToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id", nullable=false, unique=true) private User user;
 @Column(nullable=false, length=20) private String onlineVisibility="EVERYONE";
 @Column(nullable=false, length=20) private String lastSeenVisibility="EVERYONE";
 public Long getId(){return id;} public User getUser(){return user;} public void setUser(User u){user=u;} public String getOnlineVisibility(){return onlineVisibility;} public void setOnlineVisibility(String v){onlineVisibility=v;} public String getLastSeenVisibility(){return lastSeenVisibility;} public void setLastSeenVisibility(String v){lastSeenVisibility=v;}
}
