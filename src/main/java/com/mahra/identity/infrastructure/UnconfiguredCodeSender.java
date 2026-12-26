package com.mahra.identity.infrastructure;

import com.mahra.identity.application.CodeSender;
import com.mahra.identity.domain.CodeChannel;
import com.mahra.identity.domain.CodePurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Placeholder for staging/production until a real SMS/email provider is implemented behind {@link CodeSender}.
 * It deliberately fails instead of pretending to deliver codes, and never logs the code.
 */
@Component
@Profile("deployed")
class UnconfiguredCodeSender implements CodeSender {
    private static final Logger log = LoggerFactory.getLogger(UnconfiguredCodeSender.class);

    @Override
    public void send(CodeChannel channel, String destination, CodePurpose purpose, String code) {
        log.error("No {} delivery provider configured; {} code was NOT delivered", channel, purpose);
        throw new IllegalStateException("No code delivery provider configured for " + channel);
    }
}
