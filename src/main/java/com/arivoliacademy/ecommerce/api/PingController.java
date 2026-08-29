package com.arivoliacademy.ecommerce.api;

import com.arivoliacademy.ecommerce.api.dto.PingResponse;
import com.arivoliacademy.maan.core.api.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Arrays;

@RestController
@RequestMapping("/v1")
public class PingController {

    private final String applicationName;
    private final Environment environment;

    public PingController(
            @Value("${spring.application.name}") String applicationName,
            Environment environment
    ) {
        this.applicationName = applicationName;
        this.environment = environment;
    }

    @GetMapping("/ping")
    public ApiResponse<PingResponse> ping() {
        String profiles = String.join(",", Arrays.asList(environment.getActiveProfiles()));
        if (profiles.isBlank()) {
            profiles = String.join(",", Arrays.asList(environment.getDefaultProfiles()));
        }

        PingResponse body = new PingResponse(
                "UP",
                applicationName,
                profiles,
                Instant.now()
        );
        return ApiResponse.success("Ecommerce service is reachable", body);
    }
}
