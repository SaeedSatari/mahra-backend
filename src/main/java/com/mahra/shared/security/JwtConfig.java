package com.mahra.shared.security;

import com.mahra.shared.infrastructure.MahraProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.proc.DefaultJOSEObjectTypeVerifier;
import com.nimbusds.jose.proc.JWSVerificationKeySelector;
import com.nimbusds.jose.proc.SecurityContext;
import com.nimbusds.jwt.proc.DefaultJWTProcessor;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPublicKey;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * JWT signing/verification. The active key signs; every configured key verifies, which enables rotation:
 * add the new key, switch the active kid, and drop the old key after the longest access-token TTL has passed.
 */
@Configuration
class JwtConfig {
    private static final Logger log = LoggerFactory.getLogger(JwtConfig.class);

    @Bean
    JWKSet jwkSet(MahraProperties props) throws Exception {
        var jwt = props.security().jwt();
        List<JWK> keys = new ArrayList<>();
        if (!jwt.keys().isEmpty()) {
            for (var k : jwt.keys()) {
                RSAPublicKey pub = Pem.publicKey(k.publicKey());
                RSAKey.Builder b = new RSAKey.Builder(pub).keyID(k.kid()).keyUse(KeyUse.SIGNATURE)
                        .algorithm(JWSAlgorithm.RS256);
                if (k.privateKey() != null && !k.privateKey().isBlank()) {
                    b.privateKey(Pem.privateKey(k.privateKey()));
                }
                keys.add(b.build());
            }
        } else if (jwt.ephemeralKeys()) {
            log.warn("Using an EPHEMERAL JWT signing key. Development only: tokens die on restart.");
            KeyPairGenerator gen = KeyPairGenerator.getInstance("RSA");
            gen.initialize(2048);
            KeyPair pair = gen.generateKeyPair();
            keys.add(new RSAKey.Builder((RSAPublicKey) pair.getPublic())
                    .privateKey(pair.getPrivate()).keyID("ephemeral").keyUse(KeyUse.SIGNATURE)
                    .algorithm(JWSAlgorithm.RS256).build());
        } else {
            throw new IllegalStateException("No JWT signing keys configured (mahra.security.jwt.keys)");
        }
        return new JWKSet(keys);
    }

    @Bean
    ActiveSigningKey activeSigningKey(MahraProperties props, JWKSet set) {
        var jwt = props.security().jwt();
        String kid = jwt.keys().isEmpty() ? "ephemeral" : jwt.activeKid();
        if (kid == null || kid.isBlank()) {
            throw new IllegalStateException("mahra.security.jwt.active-kid is required");
        }
        JWK active = set.getKeyByKeyId(kid);
        if (active == null || !active.isPrivate()) {
            throw new IllegalStateException("Active JWT key '" + kid + "' is missing or has no private key");
        }
        return new ActiveSigningKey(kid);
    }

    @Bean
    JwtEncoder jwtEncoder(JWKSet set) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(set));
    }

    @Bean
    JwtDecoder jwtDecoder(JWKSet set, MahraProperties props) {
        DefaultJWTProcessor<SecurityContext> processor = new DefaultJWTProcessor<>();
        processor.setJWSTypeVerifier(DefaultJOSEObjectTypeVerifier.JWT);
        processor.setJWSKeySelector(new JWSVerificationKeySelector<>(JWSAlgorithm.RS256, new ImmutableJWKSet<>(set)));
        processor.setJWTClaimsSetVerifier((claims, context) -> { });
        NimbusJwtDecoder decoder = new NimbusJwtDecoder(processor);
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(props.security().jwt().issuer()));
        return decoder;
    }
}
