package com.connectly.connectly.entity;
import jakarta.persistence.*;
import java.time.LocalDateTime;
@Entity @Table(name="scheduled_messages", indexes=@Index(name="idx_scheduled_messages_due", columnList="status, scheduled_at"))
public class ScheduledMessage {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="conversation_id", nullable=false) private Conversation conversation;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="sender_id", nullable=false) private User sender;
 @Column(nullable=false, columnDefinition="TEXT") private String content;
 @Column(name="scheduled_at", nullable=false) private LocalDateTime scheduledAt;
 @Column(nullable=false, length=20) private String status="PENDING";
 @Column(name="sent_message_id") private Long sentMessageId;
 @Column(nullable=false, updatable=false) private LocalDateTime createdAt;
 @PrePersist void create(){createdAt=LocalDateTime.now();}
 public Long getId(){return id;} public Conversation getConversation(){return conversation;} public void setConversation(Conversation c){conversation=c;} public User getSender(){return sender;} public void setSender(User u){sender=u;} public String getContent(){return content;} public void setContent(String c){content=c;} public LocalDateTime getScheduledAt(){return scheduledAt;} public void setScheduledAt(LocalDateTime t){scheduledAt=t;} public String getStatus(){return status;} public void setStatus(String s){status=s;} public Long getSentMessageId(){return sentMessageId;} public void setSentMessageId(Long id){sentMessageId=id;}
}
