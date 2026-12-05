package com.driftwatch.core.config;

import com.driftwatch.core.drift.DriftEngine;
import com.driftwatch.core.guard.SecretMasker;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.ssm.SsmClient;
import software.amazon.awssdk.services.ssm.SsmClientBuilder;

import java.net.URI;

/**
 * Wires the pure domain classes (SecretMasker, DriftEngine) as beans, plus Kafka and AWS clients.
 * The domain classes stay framework-free, so they are unit-tested without a Spring context.
 */
@Configuration
public class CoreConfig {

    @Bean
    SecretMasker secretMasker(DriftwatchProperties props) {
        var m = props.masking();
        return new SecretMasker(m.sensitiveKeyPatterns(), m.fingerprintSalt(), m.entropyThreshold(), m.entropyMinLength());
    }

    @Bean
    DriftEngine driftEngine(DriftwatchProperties props) {
        return new DriftEngine(props.drift().expectedToDiffer(), props.drift().ignoredKeys());
    }

    /** 3 partitions keyed by service name: events for one service stay ordered. */
    @Bean
    NewTopic driftwatchEventsTopic(DriftwatchProperties props) {
        return TopicBuilder.name(props.eventsTopic()).partitions(3).replicas(1).build();
    }

    @Bean(destroyMethod = "close")
    SsmClient ssmClient(DriftwatchProperties props) {
        var aws = props.aws();
        SsmClientBuilder builder = SsmClient.builder().region(Region.of(aws.region()));
        AwsCredentialsProvider credentials;
        if (aws.endpoint() != null && !aws.endpoint().isBlank()) {
            // LocalStack accepts any credentials; real AWS uses the default chain (env vars, profile, IAM role).
            builder.endpointOverride(URI.create(aws.endpoint()));
            credentials = StaticCredentialsProvider.create(AwsBasicCredentials.create("test", "test"));
        } else {
            credentials = DefaultCredentialsProvider.builder().build();
        }
        return builder.credentialsProvider(credentials).build();
    }
}
