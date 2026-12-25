package com.cloudintel.usage;

import com.cloudintel.config.ApiException;
import com.cloudintel.connection.Connection;
import com.cloudintel.connection.ConnectionRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.awscore.exception.AwsServiceException;

/** Imports usage in the background: when an account is connected, on request, and once a day. */
@Service
public class UsageSync {

    /** Enough for a 90-day view plus the 90 days before it. */
    static final int HISTORY_DAYS = 185;

    private static final Logger log = LoggerFactory.getLogger(UsageSync.class);

    private final ConnectionRepository connections;
    private final UsageRepository usage;
    private final List<UsageSource> sources;
    private final AsyncTaskExecutor executor;
    private final Clock clock;

    UsageSync(
            ConnectionRepository connections,
            UsageRepository usage,
            List<UsageSource> sources,
            AsyncTaskExecutor applicationTaskExecutor,
            Clock clock) {
        this.connections = connections;
        this.usage = usage;
        this.sources = sources;
        this.executor = applicationTaskExecutor;
        this.clock = clock;
    }

    @EventListener(ApplicationReadyEvent.class)
    void recover() {
        connections.failInterruptedSyncs();
    }

    @Scheduled(cron = "${app.sync-cron}", zone = "UTC")
    void syncAll() {
        for (Connection connection : connections.readyToSync()) {
            if (connections.startSync(connection.id())) {
                run(connection);
            }
        }
    }

    public void start(Connection connection) {
        if (!connections.startSync(connection.id())) {
            throw new ApiException(HttpStatus.CONFLICT, "This account is already being updated.");
        }
        executor.execute(() -> run(connection));
    }

    private void run(Connection connection) {
        try {
            LocalDate to = LocalDate.now(clock);
            LocalDate from = firstDay(connection, to);
            UsageSource source = sources.stream()
                    .filter(s -> s.supports(connection))
                    .findFirst()
                    .orElseThrow();
            List<UsageRow> rows = source.fetch(connection, from, to);
            usage.replace(connection.id(), from, rows);
            connections.syncSucceeded(connection.id());
            log.info("Imported {} rows for connection {}", rows.size(), connection.id());
        } catch (Exception e) {
            log.warn("Import failed for connection {}", connection.id(), e);
            connections.syncFailed(connection.id(), describe(e));
        }
    }

    /** Providers keep correcting a month until its bill is final, so later imports reload the previous month too. */
    private LocalDate firstDay(Connection connection, LocalDate to) {
        if (connection.demo() || connection.lastSyncedAt() == null) {
            return to.minusDays(HISTORY_DAYS);
        }
        LocalDate lastSync = LocalDate.ofInstant(connection.lastSyncedAt(), clock.getZone());
        LocalDate from = lastSync.withDayOfMonth(1).minusMonths(1);
        LocalDate oldest = to.minusDays(HISTORY_DAYS);
        return from.isBefore(oldest) ? oldest : from;
    }

    private static String describe(Exception e) {
        if (e instanceof AwsUsageSource.UnsupportedCurrencyException) {
            return e.getMessage();
        }
        if (e instanceof AwsServiceException aws) {
            String code = aws.awsErrorDetails() == null ? "unknown" : aws.awsErrorDetails().errorCode();
            return switch (code) {
                case "AccessDenied", "AccessDeniedException" ->
                    "AWS refused access. Check that the role still exists and that Cost Explorer is turned on.";
                case "DataUnavailableException" ->
                    "AWS has no cost data for this account yet. New accounts can take a day.";
                default -> "AWS returned an error (" + code + "). The next daily import will try again.";
            };
        }
        return "The import failed. The next daily import will try again.";
    }
}
