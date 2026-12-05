package com.driftwatch.core.api;

import com.driftwatch.core.timeline.LiveEventStream;
import com.driftwatch.core.timeline.TimelineEvent;
import com.driftwatch.core.timeline.TimelineService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

@RestController
@RequestMapping("/api")
public class TimelineController {

    private final TimelineService timeline;
    private final LiveEventStream stream;

    public TimelineController(TimelineService timeline, LiveEventStream stream) {
        this.timeline = timeline;
        this.stream = stream;
    }

    @GetMapping("/timeline")
    public List<TimelineEvent> timeline(@RequestParam(required = false) String service,
                                        @RequestParam(defaultValue = "100") int limit) {
        return timeline.recent(service, limit);
    }

    /** Server-Sent Events: the browser keeps this open and receives each new event as it happens. */
    @GetMapping(path = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        return stream.subscribe();
    }
}
