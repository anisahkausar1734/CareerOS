package com.careeros.careeros_backend.service.ai.normalizer;

import tools.jackson.databind.JsonNode;

public interface ArrayFieldNormalizer {

    void normalize(
            JsonNode root
    );

}