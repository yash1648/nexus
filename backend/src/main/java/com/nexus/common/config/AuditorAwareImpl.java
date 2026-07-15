package com.nexus.common.config;

import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Returns empty auditor: we do not store the acting user as a JPA auditor.
 * Updated_at timestamps are maintained by a database trigger, so this exists
 * only to satisfy {@code @CreatedDate} wiring if ever enabled.
 */
@Component
public class AuditorAwareImpl implements AuditorAware<String> {
    @Override
    public Optional<String> getCurrentAuditor() {
        return Optional.empty();
    }
}
