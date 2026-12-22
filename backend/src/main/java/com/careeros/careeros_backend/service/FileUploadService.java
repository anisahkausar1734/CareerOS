package com.careeros.careeros_backend.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

/** Retired legacy external uploader. Private resumes stay in account-owned storage. */
@Service
public class FileUploadService {
    public String uploadFile(MultipartFile file) {
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "External file upload is disabled pending privacy, consent and configuration review");
    }
}
