package com.grocery.common.schedule;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Bật mọi job {@code @Scheduled}. Test đặt {@code grocery.scheduling.enabled=false} và gọi job trực tiếp. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty(name = "grocery.scheduling.enabled", matchIfMissing = true)
class SchedulingConfig {

}
