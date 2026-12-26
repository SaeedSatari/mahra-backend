package com.mahra.identity.application;

public record TokenPair(String accessToken, String refreshToken, String tokenType, long expiresIn) {}
