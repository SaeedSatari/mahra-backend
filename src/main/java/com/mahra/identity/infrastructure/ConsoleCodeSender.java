package com.mahra.identity.infrastructure;

import com.mahra.identity.application.CodeSender;
import com.mahra.identity.domain.CodeChannel;
import com.mahra.identity.domain.CodePurpose;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** MOCK provider for local development and tests: writes the code to the log. Never active in staging/production. */
@Component
@Profile({"local", "test"})
class ConsoleCodeSender implements CodeSender {
    private static final Logger log = LoggerFactory.getLogger(ConsoleCodeSender.class);

    @Override
    public void send(CodeChannel channel, String destination, CodePurpose purpose, String code) {
        log.info("[MOCK {}] {} code for {}: {}", channel, purpose, destination, code);
    }
}
