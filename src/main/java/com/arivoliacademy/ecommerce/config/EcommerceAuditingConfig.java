package com.arivoliacademy.ecommerce.config;

import com.arivoliacademy.maan.security.context.CurrentUserContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.AuditorAware;

import java.util.Optional;

/**
 * Overrides maan-data's default {@code maanAuditorAware} so audit columns use
 * the authenticated user id when present (falls back to {@code system}).
 */
@Configuration
public class EcommerceAuditingConfig {

    @Bean(name = "maanAuditorAware")
    @Primary
    public AuditorAware<String> maanAuditorAware() {
        return () -> {
            try {
                return Optional.of(CurrentUserContext.getRequiredUser().userId());
            } catch (RuntimeException ex) {
                return Optional.of("system");
            }
        };
    }
}
