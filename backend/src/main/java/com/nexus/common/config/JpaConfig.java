package com.nexus.common.config;

import org.springframework.context.annotation.Configuration;

/**
 * JPA configuration. created_at/updated_at are maintained by database
 * defaults and the nexus_touch_updated_at() trigger respectively, so no
 * JPA auditing is enabled here.
 */
@Configuration
public class JpaConfig {
}
