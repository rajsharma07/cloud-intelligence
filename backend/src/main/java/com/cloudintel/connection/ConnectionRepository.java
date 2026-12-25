package com.cloudintel.connection;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ConnectionRepository {

    private final JdbcClient jdbc;

    ConnectionRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Connection> list(UUID workspaceId) {
        return jdbc.sql("select * from cloud_connection where workspace_id = :workspace order by created_at, id")
                .param("workspace", workspaceId)
                .query(ConnectionRepository::map)
                .list();
    }

    public Optional<Connection> find(UUID workspaceId, UUID id) {
        return jdbc.sql("select * from cloud_connection where workspace_id = :workspace and id = :id")
                .param("workspace", workspaceId)
                .param("id", id)
                .query(ConnectionRepository::map)
                .optional();
    }

    public List<Connection> readyToSync() {
        return jdbc.sql("select * from cloud_connection where status in ('ACTIVE', 'ERROR')")
                .query(ConnectionRepository::map)
                .list();
    }

    Connection create(UUID workspaceId, Provider provider, String name, boolean demo, String externalId) {
        return jdbc.sql("""
                        insert into cloud_connection (workspace_id, provider, name, demo, status, external_id)
                        values (:workspace, :provider, :name, :demo, 'PENDING', :externalId) returning *""")
                .param("workspace", workspaceId)
                .param("provider", provider.name())
                .param("name", name)
                .param("demo", demo)
                .param("externalId", externalId)
                .query(ConnectionRepository::map)
                .single();
    }

    void setRole(UUID id, String roleArn) {
        jdbc.sql("update cloud_connection set role_arn = :role where id = :id")
                .param("role", roleArn)
                .param("id", id)
                .update();
    }

    void delete(UUID id) {
        jdbc.sql("delete from cloud_connection where id = :id").param("id", id).update();
    }

    /** Returns false when another sync of this connection is already running. */
    public boolean startSync(UUID id) {
        return jdbc.sql("update cloud_connection set status = 'SYNCING' where id = :id and status <> 'SYNCING'")
                        .param("id", id)
                        .update()
                == 1;
    }

    public void syncSucceeded(UUID id) {
        jdbc.sql("""
                        update cloud_connection
                        set status = 'ACTIVE', last_synced_at = now(), last_error = null where id = :id""")
                .param("id", id)
                .update();
    }

    public void syncFailed(UUID id, String error) {
        jdbc.sql("update cloud_connection set status = 'ERROR', last_error = :error where id = :id")
                .param("error", error)
                .param("id", id)
                .update();
    }

    /** A sync that was running when the server stopped will never finish. */
    public void failInterruptedSyncs() {
        jdbc.sql("""
                        update cloud_connection set status = 'ERROR', last_error = 'The last import was interrupted.'
                        where status = 'SYNCING'""").update();
    }

    private static Connection map(ResultSet rs, int row) throws SQLException {
        var synced = rs.getTimestamp("last_synced_at");
        return new Connection(
                rs.getObject("id", UUID.class),
                rs.getObject("workspace_id", UUID.class),
                Provider.valueOf(rs.getString("provider")),
                rs.getString("name"),
                rs.getBoolean("demo"),
                Connection.Status.valueOf(rs.getString("status")),
                rs.getString("external_id"),
                rs.getString("role_arn"),
                synced == null ? null : synced.toInstant(),
                rs.getString("last_error"));
    }
}
