package com.connectly.connectly.dto;

/** action: INVITE, ACCEPT, REJECT, END, OFFER, ANSWER or ICE. payload is the SDP / ICE JSON string. */
public record CallSignal(String action, Long conversationId, Long callId, String callType, String payload) {}
