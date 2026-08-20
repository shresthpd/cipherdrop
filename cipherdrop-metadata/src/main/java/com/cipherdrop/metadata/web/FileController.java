package com.cipherdrop.metadata.web;

import com.cipherdrop.metadata.service.FileService;
import com.cipherdrop.shared.dto.ClaimResponse;
import com.cipherdrop.shared.dto.CreateFileRequest;
import com.cipherdrop.shared.dto.CreateFileResponse;
import com.cipherdrop.shared.dto.FileStatusResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * REST API for the file lifecycle. Called by the Transfer Service (create,
 * claim, shred) and by operators/tests (status).
 */
@RestController
@RequestMapping("/api/v1/files")
public class FileController {

    private final FileService fileService;

    public FileController(FileService fileService) {
        this.fileService = fileService;
    }

    /** Register a new file and mint its envelope key. */
    @PostMapping
    public ResponseEntity<CreateFileResponse> create(
            @RequestBody(required = false) CreateFileRequest request) {
        CreateFileResponse response = fileService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** Atomic one-time claim for the single allowed download. */
    @PostMapping("/{id}/claim")
    public ClaimResponse claim(@PathVariable UUID id) {
        return fileService.claim(id);
    }

    /** Crypto-shred the file (delete its envelope key). */
    @PostMapping("/{id}/shred")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void shred(@PathVariable UUID id) {
        fileService.shred(id);
    }

    /** Non-sensitive status view. */
    @GetMapping("/{id}")
    public FileStatusResponse status(@PathVariable UUID id) {
        return fileService.getStatus(id);
    }
}
