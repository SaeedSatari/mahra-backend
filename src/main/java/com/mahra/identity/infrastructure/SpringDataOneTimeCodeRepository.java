package com.mahra.identity.infrastructure;

import com.mahra.identity.domain.OneTimeCode;
import com.mahra.identity.domain.OneTimeCodeRepository;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface SpringDataOneTimeCodeRepository extends Repository<OneTimeCode, UUID>, OneTimeCodeRepository {}
