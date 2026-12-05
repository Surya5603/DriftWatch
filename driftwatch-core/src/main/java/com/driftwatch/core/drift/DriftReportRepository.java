package com.driftwatch.core.drift;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface DriftReportRepository extends MongoRepository<DriftReport, String> {
}
