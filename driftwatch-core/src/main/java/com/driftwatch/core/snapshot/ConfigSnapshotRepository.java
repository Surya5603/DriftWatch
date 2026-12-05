package com.driftwatch.core.snapshot;

import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface ConfigSnapshotRepository extends MongoRepository<ConfigSnapshot, String> {

    Optional<ConfigSnapshot> findFirstByServiceAndEnvironmentOrderByCapturedAtDesc(String service, String environment);

    List<ConfigSnapshot> findTop20ByServiceAndEnvironmentOrderByCapturedAtDesc(String service, String environment);
}
