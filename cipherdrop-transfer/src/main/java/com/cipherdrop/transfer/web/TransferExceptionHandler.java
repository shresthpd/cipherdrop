package com.cipherdrop.transfer.web;

import com.cipherdrop.transfer.client.MetadataUnavailableException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.client.HttpStatusCodeException;

/**
 * Relays errors from downstream calls to the Metadata Service (e.g. a 404 for
 * an unknown file or a 409 for an already-claimed one) back to the client with
 * the same status, and turns Metadata outages into a clean 503.
 */
@RestControllerAdvice
public class TransferExceptionHandler {

    @ExceptionHandler(HttpStatusCodeException.class)
    public ResponseEntity<String> relayDownstream(HttpStatusCodeException ex) {
        return ResponseEntity.status(ex.getStatusCode())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ex.getResponseBodyAsString());
    }

    @ExceptionHandler(MetadataUnavailableException.class)
    public ProblemDetail handleUnavailable(MetadataUnavailableException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage());
        problem.setTitle("Service temporarily unavailable");
        return problem;
    }
}
