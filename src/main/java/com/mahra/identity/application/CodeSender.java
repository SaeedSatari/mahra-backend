package com.mahra.identity.application;

import com.mahra.identity.domain.CodeChannel;
import com.mahra.identity.domain.CodePurpose;

/** Port: delivery of one-time codes via SMS or email. Implementations must never log codes outside dev/test. */
public interface CodeSender {
    void send(CodeChannel channel, String destination, CodePurpose purpose, String code);
}
