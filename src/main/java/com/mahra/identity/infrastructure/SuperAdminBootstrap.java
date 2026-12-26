package com.mahra.identity.infrastructure;

import com.mahra.identity.Role;
import com.mahra.identity.domain.ContactNormalizer;
import com.mahra.identity.domain.PasswordPolicy;
import com.mahra.identity.domain.User;
import com.mahra.identity.domain.UserRepository;
import com.mahra.shared.infrastructure.MahraProperties;
import java.time.Clock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Creates the first SUPER_ADMIN when configured and absent. Rotate or remove the password after first login. */
@Component
class SuperAdminBootstrap implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrap.class);

    private final MahraProperties props;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final Clock clock;
    private final TransactionTemplate tx;

    SuperAdminBootstrap(MahraProperties props, UserRepository users, PasswordEncoder encoder, Clock clock,
                        PlatformTransactionManager tm) {
        this.props = props;
        this.users = users;
        this.encoder = encoder;
        this.clock = clock;
        this.tx = new TransactionTemplate(tm);
    }

    @Override
    public void run(ApplicationArguments args) {
        var cfg = props.security().bootstrap();
        if (cfg == null || !cfg.enabled()) {
            return;
        }
        String email = ContactNormalizer.email(cfg.superAdminEmail());
        PasswordPolicy.validate(cfg.superAdminPassword(), email);
        tx.executeWithoutResult(status -> {
            if (users.existsByEmail(email)) {
                return;
            }
            User admin = User.register(email, null, encoder.encode(cfg.superAdminPassword()), "Super Admin",
                    clock.instant());
            admin.grant(Role.SUPER_ADMIN, clock.instant());
            admin.markEmailVerified(clock.instant());
            users.save(admin);
            log.warn("Bootstrapped initial SUPER_ADMIN account {}", email);
        });
    }
}
