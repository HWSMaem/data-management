package de.hsbo.kommonitor.datamanagement.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mock.env.MockEnvironment;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class InternalMaintenanceConfigurationTest {
    @Test void maintenanceDisallowsHttpConnectorsInitializationAndMixedProfiles() {
        var settings=java.util.Map.of("server.port","-1","management.server.port","-1","spring.liquibase.enabled","false",
                "spring.jpa.hibernate.ddl-auto","none","spring.sql.init.mode","never");
        var environment=new MockEnvironment();settings.forEach(environment::setProperty);
        var factory=new DefaultListableBeanFactory();
        assertDoesNotThrow(()->InternalMaintenanceConfiguration.internalMaintenanceConfigurationCheck(environment).postProcessBeanFactory(factory));
        for(String key:Set.of("server.port","management.server.port","spring.liquibase.enabled")) {
            var unsafe=new MockEnvironment();settings.forEach(unsafe::setProperty);unsafe.setProperty(key,"1");
            assertThrows(IllegalStateException.class,()->InternalMaintenanceConfiguration.internalMaintenanceConfigurationCheck(unsafe)
                    .postProcessBeanFactory(factory),key);
        }
        environment.setActiveProfiles("internal-reader","internal-maintenance");
        assertThrows(IllegalStateException.class,()->InternalMaintenanceConfiguration.internalMaintenanceConfigurationCheck(environment)
                .postProcessBeanFactory(factory));
    }

    @Test void forbidsDangerousInitializationOverridesAndMissingProfileSettings() {
        var settings=java.util.Map.of("server.port","-1","spring.liquibase.enabled","false","spring.jpa.hibernate.ddl-auto","none",
                "spring.sql.init.mode","never");
        var environment=new MockEnvironment();settings.forEach(environment::setProperty);
        assertDoesNotThrow(()->InternalMaintenanceConfiguration.internalMaintenanceConfigurationCheck(environment)
                .postProcessBeanFactory(new DefaultListableBeanFactory()));
        for(String key:Set.of("spring.liquibase.enabled","spring.jpa.hibernate.ddl-auto","spring.sql.init.mode",
                "spring.jpa.generate-ddl","spring.jpa.properties.hibernate.hbm2ddl.auto",
                "jakarta.persistence.schema-generation.database.action",
                "spring.jpa.properties.jakarta.persistence.schema-generation.database.action",
                "jakarta.persistence.schema-generation.scripts.action",
                "spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action")) {
            var unsafe=new MockEnvironment();settings.forEach(unsafe::setProperty);unsafe.setProperty(key,"create");
            assertThrows(IllegalStateException.class,()->InternalMaintenanceConfiguration.internalMaintenanceConfigurationCheck(unsafe)
                    .postProcessBeanFactory(new DefaultListableBeanFactory()),key);
        }
        assertThrows(IllegalStateException.class,()->InternalMaintenanceConfiguration.internalMaintenanceConfigurationCheck(new MockEnvironment())
                .postProcessBeanFactory(new DefaultListableBeanFactory()));
    }

}
