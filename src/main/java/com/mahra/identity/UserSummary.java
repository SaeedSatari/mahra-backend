package com.mahra.identity;

import java.util.UUID;

public record UserSummary(UUID id, String email, String fullName, boolean active) {}
