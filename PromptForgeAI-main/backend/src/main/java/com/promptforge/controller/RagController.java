package com.promptforge.controller;

import com.promptforge.dto.RagDtos.*;
import com.promptforge.dto.ObservabilityDtos.PaginatedResponse;
import com.promptforge.service.RagService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentResponse upload(@RequestParam("file") MultipartFile file) {
        return ragService.upload(file);
    }

    @GetMapping("/documents")
    public PaginatedResponse<DocumentResponse> listDocuments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return PaginatedResponse.of(ragService.listDocuments(page, size));
    }

    @GetMapping("/documents/{id}/chunks")
    public List<ChunkResponse> listChunks(@PathVariable UUID id) {
        return ragService.listChunks(id);
    }

    @DeleteMapping("/documents/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@PathVariable UUID id) {
        ragService.deleteDocument(id);
    }

    @PostMapping("/query")
    public QueryResponse query(@Valid @RequestBody QueryRequest req) {
        return ragService.query(req);
    }
}
