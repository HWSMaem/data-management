package de.hsbo.kommonitor.datamanagement.config;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

@Configuration(proxyBeanMethods = false)
@Profile("internal-maintenance")
public class InternalMaintenanceConfiguration {
    @Bean
    static BeanFactoryPostProcessor internalMaintenanceConfigurationCheck(Environment environment) {
        return factory -> {
            verifyInitializationSettings(environment);
            if (!"-1".equals(environment.getProperty("server.port"))
                    || !"-1".equals(environment.getProperty("management.server.port", "-1"))
                    || environment.acceptsProfiles(Profiles.of("internal-reader"))) {
                throw new IllegalStateException("Internal maintenance requires isolated startup without HTTP connectors");
            }
        };
    }

    static void verifyInitializationSettings(Environment environment) {
        requireExplicit(environment,"spring.liquibase.enabled","false");
        requireExplicit(environment,"spring.jpa.hibernate.ddl-auto","none");
        requireExplicit(environment,"spring.sql.init.mode","never");
        require(environment,"spring.jpa.generate-ddl","false");
        require(environment,"jakarta.persistence.schema-generation.database.action","none");
        require(environment,"spring.jpa.properties.jakarta.persistence.schema-generation.database.action","none");
        require(environment,"spring.jpa.properties.hibernate.hbm2ddl.auto","none");
        require(environment,"jakarta.persistence.schema-generation.scripts.action","none");
        require(environment,"spring.jpa.properties.jakarta.persistence.schema-generation.scripts.action","none");
    }
    private static void requireExplicit(Environment environment,String key,String expected) {
        if(!expected.equals(environment.getProperty(key)))
            throw new IllegalStateException("Internal maintenance requires explicit initialization setting "+key);
    }
    private static void require(Environment environment,String key,String expected) {
        if(!expected.equals(environment.getProperty(key,expected)))
            throw new IllegalStateException("Internal maintenance forbids writable initialization setting "+key);
    }

}
