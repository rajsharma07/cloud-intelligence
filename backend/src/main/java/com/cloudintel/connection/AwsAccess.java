package com.cloudintel.connection;

import com.cloudintel.config.ApiException;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sts.StsClient;
import software.amazon.awssdk.services.sts.model.StsException;

/** Gets short-lived credentials for a customer's read-only role. Nothing is stored. */
@Component
public class AwsAccess {

    private final StsClient sts;

    AwsAccess(StsClient sts) {
        this.sts = sts;
    }

    public AwsSessionCredentials credentials(String roleArn, String externalId) {
        var credentials = sts.assumeRole(request -> request.roleArn(roleArn)
                        .externalId(externalId)
                        .roleSessionName("cloud-intelligence")
                        .durationSeconds(900))
                .credentials();
        return AwsSessionCredentials.create(
                credentials.accessKeyId(), credentials.secretAccessKey(), credentials.sessionToken());
    }

    /**
     * Checks that the role trusts us, and only with this connection's external ID. A role that accepts any external ID
     * could be connected by someone other than its owner.
     */
    void verify(String roleArn, String externalId) {
        try {
            credentials(roleArn, externalId);
        } catch (StsException e) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "AWS refused access to this role. Check the ARN, and that the role was created from this connection's template. New roles can take a minute to work.");
        } catch (SdkException e) {
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY, "This server could not reach AWS. Check its AWS credentials and network.");
        }
        try {
            credentials(roleArn, UUID.randomUUID().toString());
        } catch (StsException expected) {
            return;
        } catch (SdkException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "This server could not reach AWS. Try again.");
        }
        throw new ApiException(
                HttpStatus.BAD_REQUEST,
                "This role does not require an external ID, so it is not safe to connect. Create it from this connection's template.");
    }
}
