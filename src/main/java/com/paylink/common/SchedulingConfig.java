package com.paylink.common;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Tests switch scheduling off and call the jobs themselves. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "paylink.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
