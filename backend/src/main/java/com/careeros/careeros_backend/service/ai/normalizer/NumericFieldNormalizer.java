package com.careeros.careeros_backend.service.ai.normalizer;

import tools.jackson.databind.JsonNode;

public interface NumericFieldNormalizer {

    void normalize(
            JsonNode root
    );

}