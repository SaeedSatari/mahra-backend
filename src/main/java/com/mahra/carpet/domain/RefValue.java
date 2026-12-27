package com.mahra.carpet.domain;

import java.io.Serializable;

/** A controlled-vocabulary entry. Serializable because it is cached in Redis. */
public record RefValue(String code, String nameFa, String nameEn, int sortOrder) implements Serializable {}
