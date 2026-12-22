package com.careeros.careeros_backend.service.ai.normalizer;

import tools.jackson.databind.JsonNode;

public interface StringFieldNormalizer {

    void normalize(
            JsonNode root
    );

}