package com.mahra.support;

import com.mahra.identity.application.CodeSender;
import com.mahra.identity.domain.CodeChannel;
import com.mahra.identity.domain.CodePurpose;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** Replaces the console sender so tests can read the codes that would have been delivered. */
@TestConfiguration
public class CapturingCodeSenderConfig {
    public static final Map<String, String> CODES = new ConcurrentHashMap<>();

    public static String lastCode(String destination, CodePurpose purpose) {
        return CODES.get(destination + "|" + purpose);
    }

    @Bean
    @Primary
    CodeSender capturingCodeSender() {
        return (CodeChannel channel, String destination, CodePurpose purpose, String code) ->
                CODES.put(destination + "|" + purpose, code);
    }
}
