package com.mahra.identity.domain;

import java.util.Optional;
import java.util.UUID;

public interface OneTimeCodeRepository {
    OneTimeCode save(OneTimeCode code);

    Optional<OneTimeCode> findFirstByUserIdAndPurposeOrderByCreatedAtDesc(UUID userId, CodePurpose purpose);
}
