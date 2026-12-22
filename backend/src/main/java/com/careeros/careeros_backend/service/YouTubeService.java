package com.careeros.careeros_backend.service;

import com.careeros.careeros_backend.dto.YouTubeVideoResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

/** Retired legacy YouTube API. Learning Resources provides ordinary reviewed links. */
@Service
public class YouTubeService {
    public List<YouTubeVideoResponse> searchVideos(String skill) {
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "External video search is disabled pending privacy, consent and configuration review");
    }
}
