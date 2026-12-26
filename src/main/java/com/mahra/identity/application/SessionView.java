package com.mahra.identity.application;

import java.time.Instant;
import java.util.UUID;

public record SessionView(UUID sessionId, Instant lastRefreshedAt, Instant expiresAt) {}
