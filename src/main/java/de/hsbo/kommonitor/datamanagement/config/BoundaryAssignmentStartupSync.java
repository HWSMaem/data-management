package de.hsbo.kommonitor.datamanagement.config;

import de.hsbo.kommonitor.datamanagement.api.impl.accesscontrol.spatial.boundary.BoundaryAssignmentUpdater;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Migration and view setup finish before order 4; HTTP remains closed until the initial scan finishes. */
@Component
@org.springframework.context.annotation.Profile("!internal-maintenance")
public class BoundaryAssignmentStartupSync extends OncePerRequestFilter
        implements ApplicationListener<ContextRefreshedEvent>, Ordered {
    public static final long RETRY_SECONDS = 5;
    private final BoundaryAssignmentUpdater updater;
    private final ApplicationContext applicationContext;
    private final AtomicBoolean started = new AtomicBoolean();
    private final ScheduledExecutorService retries = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "boundary-assignment-retry");
        thread.setDaemon(true);
        return thread;
    });

    public BoundaryAssignmentStartupSync(BoundaryAssignmentUpdater updater, ApplicationContext applicationContext) {
        this.updater = updater;
        this.applicationContext = applicationContext;
    }

    @Override public int getOrder() { return 4; }

    @Override public void onApplicationEvent(ContextRefreshedEvent event) {
        if (event.getApplicationContext() != applicationContext || !started.compareAndSet(false, true)) return;
        updater.synchronizeAll();
        retries.scheduleWithFixedDelay(updater::retryPending, RETRY_SECONDS, RETRY_SECONDS, TimeUnit.SECONDS);
    }

    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                             FilterChain chain) throws ServletException, IOException {
        if (!updater.isInitialized()) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setHeader("Retry-After", Long.toString(RETRY_SECONDS));
            return;
        }
        chain.doFilter(request, response);
    }

    @PreDestroy public void stopRetries() { retries.shutdownNow(); }
}
