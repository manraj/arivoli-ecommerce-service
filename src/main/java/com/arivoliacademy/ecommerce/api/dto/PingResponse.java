package com.arivoliacademy.ecommerce.api.dto;

import java.time.Instant;

public record PingResponse(
        String status,
        String service,
        String profile,
        Instant timestamp
) {
}
