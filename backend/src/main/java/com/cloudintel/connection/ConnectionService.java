package com.cloudintel.connection;

import com.cloudintel.config.ApiException;
import com.cloudintel.config.AppProperties;
import com.cloudintel.usage.UsageSync;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
class ConnectionService {

    /** Cost Explorer charges the customer for each request, and its data only changes a few times a day. */
    private static final Duration MIN_LIVE_SYNC_INTERVAL = Duration.ofHours(1);

    private final ConnectionRepository connections;
    private final AwsAccess aws;
    private final UsageSync sync;
    private final AppProperties properties;
    private final Clock clock;

    ConnectionService(
            ConnectionRepository connections, AwsAccess aws, UsageSync sync, AppProperties properties, Clock clock) {
        this.connections = connections;
        this.aws = aws;
        this.sync = sync;
        this.properties = properties;
        this.clock = clock;
    }

    List<Connection> list(UUID workspaceId) {
        return connections.list(workspaceId);
    }

    Connection addDemo(UUID workspaceId, Provider provider) {
        boolean exists = connections.list(workspaceId).stream().anyMatch(c -> c.demo() && c.provider() == provider);
        if (exists) {
            throw new ApiException(HttpStatus.CONFLICT, "This sample account is already connected.");
        }
        String label =
                switch (provider) {
                    case AWS -> "AWS";
                    case AZURE -> "Azure";
                    case GCP -> "Google Cloud";
                };
        Connection connection = connections.create(workspaceId, provider, "Sample " + label, true, null);
        sync.start(connection);
        return get(workspaceId, connection.id());
    }

    Connection beginAws(UUID workspaceId, String name) {
        requireAws();
        return connections.create(
                workspaceId, Provider.AWS, name.strip(), false, UUID.randomUUID().toString());
    }

    Connection verifyAws(UUID workspaceId, UUID id, String roleArn) {
        requireAws();
        Connection connection = get(workspaceId, id);
        if (connection.externalId() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "A sample account does not need a role.");
        }
        aws.verify(roleArn, connection.externalId());
        connections.setRole(id, roleArn);
        sync.start(get(workspaceId, id));
        return get(workspaceId, id);
    }

    Connection syncNow(UUID workspaceId, UUID id) {
        Connection connection = get(workspaceId, id);
        if (connection.status() == Connection.Status.PENDING) {
            throw new ApiException(HttpStatus.CONFLICT, "Finish connecting this account first.");
        }
        if (!connection.demo()
                && connection.status() == Connection.Status.ACTIVE
                && connection.lastSyncedAt().plus(MIN_LIVE_SYNC_INTERVAL).isAfter(clock.instant())) {
            throw new ApiException(
                    HttpStatus.TOO_MANY_REQUESTS, "This account was updated less than an hour ago. Try again later.");
        }
        sync.start(connection);
        return get(workspaceId, id);
    }

    void delete(UUID workspaceId, UUID id) {
        connections.delete(get(workspaceId, id).id());
    }

    String awsTemplate(UUID workspaceId, UUID id) {
        requireAws();
        Connection connection = get(workspaceId, id);
        if (connection.externalId() == null) {
            throw ApiException.notFound("The template");
        }
        return """
                AWSTemplateFormatVersion: "2010-09-09"
                Description: Read-only access to cost data for Cloud Intelligence
                Resources:
                  CostReaderRole:
                    Type: AWS::IAM::Role
                    Properties:
                      AssumeRolePolicyDocument:
                        Version: "2012-10-17"
                        Statement:
                          - Effect: Allow
                            Principal:
                              AWS: "%s"
                            Action: sts:AssumeRole
                            Condition:
                              StringEquals:
                                sts:ExternalId: "%s"
                      Policies:
                        - PolicyName: ReadCosts
                          PolicyDocument:
                            Version: "2012-10-17"
                            Statement:
                              - Effect: Allow
                                Action: ce:GetCostAndUsage
                                Resource: "*"
                Outputs:
                  RoleArn:
                    Description: Paste this value into Cloud Intelligence
                    Value: !GetAtt CostReaderRole.Arn
                """
                .formatted(properties.aws().principalArn(), connection.externalId());
    }

    private Connection get(UUID workspaceId, UUID id) {
        return connections.find(workspaceId, id).orElseThrow(() -> ApiException.notFound("The account"));
    }

    private void requireAws() {
        if (!properties.aws().configured()) {
            throw new ApiException(
                    HttpStatus.CONFLICT, "AWS connections are not set up on this server. Set AWS_PRINCIPAL_ARN first.");
        }
    }
}
