package com.mahra.carpet.application;

import com.mahra.carpet.domain.RefValue;
import com.mahra.carpet.domain.ReferenceCategory;
import com.mahra.carpet.domain.ReferenceDataRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class ReferenceDataService {
    private final ReferenceDataRepository repository;

    ReferenceDataService(ReferenceDataRepository repository) {
        this.repository = repository;
    }

    /** Reference data only changes through migrations, so it is cached with a long TTL (policy: reference-data). */
    @Cacheable(cacheNames = "reference-data", key = "#category.name()")
    public List<RefValue> list(ReferenceCategory category) {
        return new ArrayList<>(repository.findActive(category));
    }
}
