package de.hsbo.kommonitor.datamanagement;

import de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults.PrivateResultMaintenanceCommand;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.boot.security.autoconfigure.SecurityAutoConfiguration;
import org.springframework.boot.web.servlet.support.SpringBootServletInitializer;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.core.env.Profiles;

@SpringBootApplication(exclude = { SecurityAutoConfiguration.class })
@ComponentScan("de.hsbo.kommonitor")
@EntityScan( basePackages = {"de.hsbo.kommonitor"} )
public class KomMonitorManagementRunner extends SpringBootServletInitializer{

    public static void main(String[] args) {
        var application=SpringApplication.run(KomMonitorManagementRunner.class, args);
        if(application.getEnvironment().acceptsProfiles(Profiles.of("internal-maintenance"))) {
            int status;
            try(application) {
                status=application.getBean(PrivateResultMaintenanceCommand.class).execute(System.in,System.out);
            }
            System.exit(status);
        }
    }
}
