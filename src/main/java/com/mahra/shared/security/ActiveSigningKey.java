package com.mahra.shared.security;

/** Identifies which configured key signs new access tokens. */
public record ActiveSigningKey(String kid) {}
