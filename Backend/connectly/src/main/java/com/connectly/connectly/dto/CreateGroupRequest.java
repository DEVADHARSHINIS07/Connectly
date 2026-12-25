package com.connectly.connectly.dto;

import java.util.List;

public record CreateGroupRequest(String name, List<Long> memberIds) {}
