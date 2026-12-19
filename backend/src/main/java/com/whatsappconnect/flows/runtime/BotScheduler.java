package com.whatsappconnect.flows.runtime;

import org.springframework.context.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.*;

/** Real scheduling is excluded in tests; tests drive the same worker explicitly. */
@Configuration(proxyBeanMethods=false) @Profile("database & !test") @EnableScheduling
@ConditionalOnProperty(name="wc.automation.enabled",havingValue="true",matchIfMissing=true)
public class BotScheduler {
    private final BotWorker worker;
    public BotScheduler(BotWorker worker){this.worker=worker;}
    @Scheduled(fixedDelayString="${wc.automation.poll-ms:1000}") public void poll(){worker.tick();}
}
