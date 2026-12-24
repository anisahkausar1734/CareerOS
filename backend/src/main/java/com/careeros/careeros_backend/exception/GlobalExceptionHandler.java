package com.careeros.careeros_backend.exception;

import com.careeros.careeros_backend.dto.AuthResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.careeros.careeros_backend.exception.ResumeAnalysisException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<AuthResponse> handleUserNotFoundException(
            UserNotFoundException ex
    ) {

        AuthResponse response = AuthResponse.builder()
                .success(false)
                .message(ex.getMessage())
                .build();

        return new ResponseEntity<>(
                response,
                HttpStatus.NOT_FOUND
        );
    }

    @ExceptionHandler(ResumeNotFoundException.class)
    public ResponseEntity<AuthResponse> handleResumeNotFoundException(
            ResumeNotFoundException ex
    ) {

        AuthResponse response = AuthResponse.builder()
                .success(false)
                .message(ex.getMessage())
                .build();

        return new ResponseEntity<>(
                response,
                HttpStatus.NOT_FOUND
        );
    }
@ExceptionHandler(ResumeAnalysisException.class)
public ResponseEntity<AuthResponse>
handleResumeAnalysisException(
        ResumeAnalysisException ex
) {

    AuthResponse response =
            AuthResponse.builder()
                    .success(false)
                    .message(ex.getMessage())
                    .build();

    return new ResponseEntity<>(
            response,
            HttpStatus.BAD_REQUEST
    );
}
    @ExceptionHandler(org.springframework.web.server.ResponseStatusException.class)
    public ResponseEntity<AuthResponse> handleStatus(org.springframework.web.server.ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(AuthResponse.builder().success(false).message(ex.getReason()).build());
    }
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<AuthResponse> handleUploadSize(org.springframework.web.multipart.MaxUploadSizeExceededException ex) {
        return ResponseEntity.status(413).body(AuthResponse.builder().success(false).message("PDF exceeds upload limit").build());
    }
    @ExceptionHandler({org.springframework.http.converter.HttpMessageNotReadableException.class,
            org.springframework.web.bind.MissingServletRequestParameterException.class,
            org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
            org.springframework.web.multipart.support.MissingServletRequestPartException.class})
    public ResponseEntity<AuthResponse> handleInvalidRequest(Exception ignored) {
        return ResponseEntity.badRequest().body(AuthResponse.builder().success(false)
                .message("Invalid or incomplete request. Check the submitted fields.").build());
    }
    @ExceptionHandler({org.springframework.dao.DataAccessResourceFailureException.class,
            org.springframework.dao.QueryTimeoutException.class,
            com.mongodb.MongoTimeoutException.class,
            com.mongodb.MongoSocketException.class})
    public ResponseEntity<AuthResponse> handleDatabaseUnavailable(Exception ignored) {
        // A write may have committed before a connection failure. Do not replay automatically.
        return ResponseEntity.status(503).cacheControl(org.springframework.http.CacheControl.noStore())
                .body(AuthResponse.builder().success(false).message("Service temporarily unavailable. Refresh before retrying changes.").build());
    }
    @ExceptionHandler(Exception.class)
    public ResponseEntity<AuthResponse> handleException(
            Exception ex
    ) {

        AuthResponse response = AuthResponse.builder()
                .success(false)
                .message("Something went wrong. Please try again later.")
                .build();

        return new ResponseEntity<>(
                response,
                HttpStatus.INTERNAL_SERVER_ERROR
        );
    }
}