package com.careeros.careeros_backend.service.ai.normalizer;

import tools.jackson.databind.JsonNode;

public interface DtoFieldNormalizer {

    void normalize(

            JsonNode root,

            Class<?> dtoClass

    );

}