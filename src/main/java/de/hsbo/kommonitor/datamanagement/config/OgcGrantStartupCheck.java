package de.hsbo.kommonitor.datamanagement.config;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.SpatialAccessGrantRepository;
import de.hsbo.kommonitor.datamanagement.api.impl.webservice.management.GeoserverPropertiesConstants;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.core.Ordered;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Warns about active OGC publication without loading grant identities or geometries.
 * This check does not inspect or secure previously published layers. Their removal
 * or protection requires a separate operator check, even when publication is off.
 */
@Component
public class OgcGrantStartupCheck implements ApplicationListener<ContextRefreshedEvent>, Ordered {
    private static final Logger LOGGER = LoggerFactory.getLogger(OgcGrantStartupCheck.class);

    private final SpatialAccessGrantRepository grants;
    private final Environment environment;
    private final ApplicationContext applicationContext;
    private final AtomicBoolean checked = new AtomicBoolean();

    public OgcGrantStartupCheck(SpatialAccessGrantRepository grants, Environment environment,
                               ApplicationContext applicationContext) {
        this.grants = grants;
        this.environment = environment;
        this.applicationContext = applicationContext;
    }

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        if (event.getApplicationContext() != applicationContext || !checked.compareAndSet(false, true)) {
            return;
        }
        // Keep the same parsing as GeoserverManager, including the existing semicolon behavior.
        if (!Boolean.parseBoolean(environment.getProperty(
                GeoserverPropertiesConstants.OGC_ENABLE_SERVICE_PUBLICATION))) {
            return;
        }
        long count = grants.count();
        if (count > 0) {
            LOGGER.warn("OGC publication is enabled while {} spatial access grants exist. "
                    + "OGC services do not enforce spatial access grants.", count);
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
