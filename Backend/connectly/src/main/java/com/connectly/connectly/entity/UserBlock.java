package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="user_blocks", uniqueConstraints=@UniqueConstraint(name="uk_user_block", columnNames={"blocker_id","blocked_id"}))
public class UserBlock {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="blocker_id", nullable=false) private User blocker;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="blocked_id", nullable=false) private User blocked;
 @Column(nullable=false, updatable=false) private LocalDateTime createdAt;
 @PrePersist void create(){createdAt=LocalDateTime.now();}
 public Long getId(){return id;} public User getBlocker(){return blocker;} public void setBlocker(User u){blocker=u;} public User getBlocked(){return blocked;} public void setBlocked(User u){blocked=u;} public LocalDateTime getCreatedAt(){return createdAt;}
}
