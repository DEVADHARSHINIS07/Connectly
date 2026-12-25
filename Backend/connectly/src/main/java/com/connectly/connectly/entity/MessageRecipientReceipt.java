package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name="message_recipient_receipts", uniqueConstraints=@UniqueConstraint(name="uk_message_recipient_receipt", columnNames={"message_id","user_id"}), indexes=@Index(name="idx_receipts_user_status", columnList="user_id,status"))
public class MessageRecipientReceipt {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="message_id",nullable=false) private Message message;
 @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id",nullable=false) private User user;
 @Enumerated(EnumType.STRING) @Column(nullable=false,length=20) private MessageStatus status=MessageStatus.SENT;
 private LocalDateTime deliveredAt; private LocalDateTime readAt;
 public Long getId(){return id;} public Message getMessage(){return message;} public void setMessage(Message m){message=m;} public User getUser(){return user;} public void setUser(User u){user=u;} public MessageStatus getStatus(){return status;} public void setStatus(MessageStatus s){status=s;} public LocalDateTime getDeliveredAt(){return deliveredAt;} public void setDeliveredAt(LocalDateTime t){deliveredAt=t;} public LocalDateTime getReadAt(){return readAt;} public void setReadAt(LocalDateTime t){readAt=t;}
}
