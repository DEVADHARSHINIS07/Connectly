package com.connectly.connectly.service;

import com.connectly.connectly.dto.CallSignal;
import com.connectly.connectly.entity.CallLog;
import com.connectly.connectly.entity.CallLog.Status;
import com.connectly.connectly.entity.User;
import com.connectly.connectly.repository.CallLogRepository;
import com.connectly.connectly.repository.UserRepository;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** Signaling only: audio/video flows peer to peer (or via TURN), never through this server. */
@Service
public class CallService {
    private static final String QUEUE = "/queue/calls";

    private final CallLogRepository calls;
    private final UserRepository users;
    private final ChatService chat;
    private final SimpMessagingTemplate messaging;

    public CallService(CallLogRepository calls, UserRepository users, ChatService chat, SimpMessagingTemplate messaging) {
        this.calls = calls;
        this.users = users;
        this.chat = chat;
        this.messaging = messaging;
    }

    @Transactional
    public synchronized void handle(String email, CallSignal signal) {
        if (signal == null || signal.action() == null) throw new IllegalArgumentException("Call action is required");
        if (signal.payload() != null && signal.payload().length() > 32_000) {
            throw new IllegalArgumentException("Signaling payload is too large");
        }
        if ("INVITE".equals(signal.action())) {
            invite(email, signal);
            return;
        }
        Long me = chat.getUserId(email);
        CallLog call = calls.findById(signal.callId() == null ? -1L : signal.callId())
                .filter(c -> c.getCallerId().equals(me) || c.getCalleeId().equals(me))
                .orElseThrow(() -> new IllegalArgumentException("Call not found"));
        boolean callee = call.getCalleeId().equals(me);
        boolean live = call.getStatus() == Status.RINGING || call.getStatus() == Status.ACCEPTED;
        if (!live) throw new IllegalArgumentException("Call has already ended");

        switch (signal.action()) {
            case "ACCEPT" -> {
                if (!callee || call.getStatus() != Status.RINGING) throw new IllegalArgumentException("Cannot accept this call");
                chat.validateCanSend(email, call.getConversationId());
                call.setStatus(Status.ACCEPTED);
                call.setAnsweredAt(LocalDateTime.now());
            }
            case "REJECT" -> {
                if (!callee || call.getStatus() != Status.RINGING) throw new IllegalArgumentException("Cannot reject this call");
                finish(call, Status.REJECTED);
            }
            case "END" -> finish(call, call.getStatus() == Status.ACCEPTED ? Status.ENDED
                    : callee ? Status.REJECTED : Status.CANCELLED);
            case "OFFER", "ANSWER", "ICE" -> chat.validateCanSend(email, call.getConversationId());
            default -> throw new IllegalArgumentException("Unknown call action");
        }
        send(callee ? call.getCallerId() : call.getCalleeId(), signal.action(), call, signal.payload());
    }

    private void invite(String email, CallSignal signal) {
        if (signal.conversationId() == null) throw new IllegalArgumentException("Conversation id is required");
        String type = "VIDEO".equals(signal.callType()) ? "VIDEO" : "AUDIO";
        chat.validateCanSend(email, signal.conversationId());
        String otherEmail = chat.getOtherMemberEmail(email, signal.conversationId());
        Long me = chat.getUserId(email);
        User other = users.findByEmail(otherEmail).orElseThrow();
        if (!other.isEnabled()) throw new IllegalArgumentException("User is unavailable");
        List<Status> open = List.of(Status.RINGING, Status.ACCEPTED);
        if (calls.isBusy(me, open) || calls.isBusy(other.getId(), open)) throw new IllegalArgumentException("User is busy");
        CallLog call = new CallLog();
        call.setConversationId(signal.conversationId());
        call.setCallerId(me);
        call.setCalleeId(other.getId());
        call.setCallType(type);
        calls.save(call);
        send(other.getId(), "INVITE", call, signal.payload());
        send(me, "CREATED", call, null);
    }

    private void finish(CallLog call, Status status) {
        call.setStatus(status);
        call.setEndedAt(LocalDateTime.now());
    }

    private void send(Long userId, String action, CallLog call, String payload) {
        users.findById(userId).ifPresent(u -> messaging.convertAndSendToUser(u.getEmail(), QUEUE, Map.of(
                "action", action,
                "callId", call.getId(),
                "conversationId", call.getConversationId(),
                "callType", call.getCallType(),
                "payload", payload == null ? "" : payload)));
    }

    @Transactional(readOnly = true)
    public List<CallLog> history(String email) { return calls.history(chat.getUserId(email)); }

    /** Unanswered calls become MISSED; calls left open by a crashed client are closed. */
    @Scheduled(fixedDelay = 10000)
    @Transactional
    public synchronized void expire() {
        for (CallLog call : calls.findByStatusAndStartedAtBefore(Status.RINGING, LocalDateTime.now().minusSeconds(45))) {
            finish(call, Status.MISSED);
            send(call.getCallerId(), "MISSED", call, null);
            send(call.getCalleeId(), "MISSED", call, null);
        }
        for (CallLog call : calls.findByStatusAndStartedAtBefore(Status.ACCEPTED, LocalDateTime.now().minusHours(4))) {
            finish(call, Status.ENDED);
        }
    }
}
