package com.cloudintel.connection;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sts.StsClient;

@Configuration
class AwsClients {

    /** Uses the server's own AWS identity from the default credential chain, resolved on first use. */
    @Bean
    StsClient stsClient() {
        return StsClient.builder().region(Region.US_EAST_1).build();
    }
}
