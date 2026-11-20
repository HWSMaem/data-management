package de.hsbo.kommonitor.datamanagement.spatialaccess.context;

import de.hsbo.kommonitor.datamanagement.KomMonitorManagementRunner;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.*;
import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.*;
import de.hsbo.kommonitor.datamanagement.config.BoundaryAssignmentStartupSync;
import de.hsbo.kommonitor.datamanagement.config.OgcGrantStartupCheck;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.availability.ApplicationAvailability;
import org.springframework.boot.availability.ReadinessState;

/** Separate JVM entry point, with no test configurations on its classpath. */
public final class ContextApplicationProbe {
    private ContextApplicationProbe() { }

    public static void main(String[] args) {
        var context = SpringApplication.run(KomMonitorManagementRunner.class, args);
        for (Class<?> bean : new Class<?>[] { SpatialAccessLocks.class, SpatialAccessGrantManager.class,
                SpatialAccessGrantRepository.class, SpatialAccessTargetGuard.class,
                SpatialAccessGrantsController.class, SpatialAccessGrantPreviewController.class,
                SpatialAccessGrantRequestAdvice.class, SpatialAccessGrantErrorAdvice.class,
                BoundaryAssignmentService.class, BoundaryAssignmentTransactions.class,
                BoundaryAssignmentUpdater.class, BoundaryAssignmentOverviewAdvice.class,
                BoundaryAssignmentStartupSync.class, OgcGrantStartupCheck.class }) {
            context.getBean(bean);
        }
        if (!context.getBean(BoundaryAssignmentUpdater.class).isInitialized()
                || context.getBean(ApplicationAvailability.class).getReadinessState()
                != ReadinessState.ACCEPTING_TRAFFIC) {
            context.close();
            throw new IllegalStateException("The real application has not reached readiness");
        }
        System.out.println("B3_CONTEXT_BEANS_RESOLVED_AND_READY");
    }
}
