package com.cloudintel.auth;

import java.io.Serializable;
import java.util.UUID;

/** The signed-in user. Every data query is scoped by {@link #workspaceId()}. */
public record CurrentUser(UUID id, UUID workspaceId, String email) implements Serializable {}
