package com.driftwatch.core.timeline;

import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface TimelineEventRepository extends MongoRepository<TimelineEvent, String> {

    List<TimelineEvent> findByServiceOrderByOccurredAtDesc(String service, Pageable page);

    List<TimelineEvent> findAllByOrderByOccurredAtDesc(Pageable page);
}
