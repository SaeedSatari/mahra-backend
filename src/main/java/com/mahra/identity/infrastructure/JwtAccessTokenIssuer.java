package com.mahra.identity.infrastructure;

import com.mahra.identity.Role;
import com.mahra.identity.application.AccessToken;
import com.mahra.identity.application.AccessTokenIssuer;
import com.mahra.shared.infrastructure.MahraProperties;
import com.mahra.shared.security.ActiveSigningKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

@Component
class JwtAccessTokenIssuer implements AccessTokenIssuer {
    private final JwtEncoder encoder;
    private final ActiveSigningKey signingKey;
    private final MahraProperties props;
    private final Clock clock;

    JwtAccessTokenIssuer(JwtEncoder encoder, ActiveSigningKey signingKey, MahraProperties props, Clock clock) {
        this.encoder = encoder;
        this.signingKey = signingKey;
        this.props = props;
        this.clock = clock;
    }

    @Override
    public AccessToken issue(UUID userId, Set<Role> roles) {
        Instant now = clock.instant();
        Duration ttl = props.security().jwt().accessTokenTtl();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(props.security().jwt().issuer())
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .id(UUID.randomUUID().toString())
                .claim("roles", roles.stream().map(Role::name).sorted().toList())
                .build();
        JwsHeader header = JwsHeader.with(SignatureAlgorithm.RS256).keyId(signingKey.kid()).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(token, ttl.toSeconds());
    }
}
