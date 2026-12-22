package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.ResumePdfRequestDTO;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** The legacy refinement export was never released. Retire its iText dependency. */
@Service
public class ResumePdfService {
    public byte[] generatePdf(ResumePdfRequestDTO request) {
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Legacy résumé export is disabled; use the private Resume Center download.");
    }
}
