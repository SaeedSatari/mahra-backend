package com.mahra.identity.infrastructure;

import com.mahra.identity.domain.RefreshToken;
import com.mahra.identity.domain.RefreshTokenRepository;
import java.util.UUID;
import org.springframework.data.repository.Repository;

interface SpringDataRefreshTokenRepository extends Repository<RefreshToken, UUID>, RefreshTokenRepository {}
