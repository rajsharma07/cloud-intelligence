package com.cloudintel.connection;

import java.time.Instant;
import java.util.UUID;

public record Connection(
        UUID id,
        UUID workspaceId,
        Provider provider,
        String name,
        boolean demo,
        Status status,
        String externalId,
        String roleArn,
        Instant lastSyncedAt,
        String lastError) {

    public enum Status {
        PENDING,
        SYNCING,
        ACTIVE,
        ERROR
    }
}
