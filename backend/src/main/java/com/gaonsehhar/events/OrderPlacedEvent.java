package com.gaonsehhar.events;

import java.util.Map;

/** Published inside the order transaction; listeners act on it after commit. quantities = productId -> units ordered. */
public record OrderPlacedEvent(Long orderId, Map<Long,Integer> quantities) {}
