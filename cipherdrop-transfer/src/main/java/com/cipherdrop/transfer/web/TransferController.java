package com.cipherdrop.transfer.web;

import com.cipherdrop.shared.dto.ClaimResponse;
import com.cipherdrop.transfer.service.TransferService;
import com.cipherdrop.transfer.web.dto.UploadResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Streaming upload/download endpoints. Bodies are read from and written to the
 * raw servlet streams so nothing is buffered in memory; virtual threads keep
 * many long-lived transfers cheap.
 */
@RestController
@RequestMapping("/api/v1")
public class TransferController {

    private final TransferService transferService;

    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    /** Streams an (already client-encrypted) body into storage. */
    @PostMapping(value = "/upload", consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<UploadResponse> upload(
            HttpServletRequest request,
            @RequestParam(value = "sizeBucket", required = false) Long sizeBucket,
            @RequestHeader(value = "X-Notify-Email", required = false) String notifyEmail) throws Exception {
        UploadResponse response = transferService.upload(request.getInputStream(), sizeBucket, notifyEmail);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /** Claims and streams the single allowed download, then destroys the file. */
    @GetMapping("/download/{id}")
    public void download(@PathVariable("id") UUID id,
                         HttpServletResponse response) throws Exception {
        // Claim first: if this fails, the exception is relayed before any bytes
        // are written and the response is not committed.
        ClaimResponse claim = transferService.claim(id);

        response.setStatus(HttpStatus.OK.value());
        response.setContentType(MediaType.APPLICATION_OCTET_STREAM_VALUE);
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
                "attachment; filename=\"cipherdrop-download.bin\"");

        transferService.streamAndDestroy(claim, response.getOutputStream());
    }
}
