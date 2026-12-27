package com.connectly.connectly.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "call_logs", indexes = {
        @Index(name = "idx_calls_caller", columnList = "caller_id,status"),
        @Index(name = "idx_calls_callee", columnList = "callee_id,status")})
public class CallLog {
    public enum Status { RINGING, ACCEPTED, REJECTED, CANCELLED, ENDED, MISSED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(name = "conversation_id", nullable = false) private Long conversationId;
    @Column(name = "caller_id", nullable = false) private Long callerId;
    @Column(name = "callee_id", nullable = false) private Long calleeId;
    @Column(name = "call_type", nullable = false, length = 10) private String callType;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private Status status = Status.RINGING;
    @Column(name = "started_at", nullable = false) private LocalDateTime startedAt = LocalDateTime.now();
    @Column(name = "answered_at") private LocalDateTime answeredAt;
    @Column(name = "ended_at") private LocalDateTime endedAt;

    public Long getId() { return id; }
    public Long getConversationId() { return conversationId; }
    public void setConversationId(Long v) { conversationId = v; }
    public Long getCallerId() { return callerId; }
    public void setCallerId(Long v) { callerId = v; }
    public Long getCalleeId() { return calleeId; }
    public void setCalleeId(Long v) { calleeId = v; }
    public String getCallType() { return callType; }
    public void setCallType(String v) { callType = v; }
    public Status getStatus() { return status; }
    public void setStatus(Status v) { status = v; }
    public LocalDateTime getStartedAt() { return startedAt; }
    public LocalDateTime getAnsweredAt() { return answeredAt; }
    public void setAnsweredAt(LocalDateTime v) { answeredAt = v; }
    public LocalDateTime getEndedAt() { return endedAt; }
    public void setEndedAt(LocalDateTime v) { endedAt = v; }
}
