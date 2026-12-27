package com.mahra.carpet.domain;

import java.util.List;

public interface ReferenceDataRepository {
    List<RefValue> findActive(ReferenceCategory category);
}
