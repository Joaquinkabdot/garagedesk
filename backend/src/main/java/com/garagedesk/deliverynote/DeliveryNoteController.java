package com.garagedesk.deliverynote;

import com.garagedesk.common.PageResponse;
import com.garagedesk.common.UnprocessableException;
import com.garagedesk.deliverynote.DeliveryNoteDtos.AiStatus;
import com.garagedesk.deliverynote.DeliveryNoteDtos.DeliveryNoteSummary;
import com.garagedesk.deliverynote.DeliveryNoteDtos.DeliveryNoteView;
import com.garagedesk.deliverynote.DeliveryNoteDtos.LineAssignment;
import com.garagedesk.deliverynote.DeliveryNoteDtos.TextUpload;
import com.garagedesk.deliverynote.extraction.DeliveryNoteSource;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.io.IOException;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Delivery notes")
@RestController
@RequestMapping("/api/delivery-notes")
@PreAuthorize("hasAnyRole('ADMIN','RECEPTION')")
public class DeliveryNoteController {

    private final DeliveryNoteService service;

    public DeliveryNoteController(DeliveryNoteService service) {
        this.service = service;
    }

    @Operation(summary = "Which extractor is active (Claude or the offline parser)")
    @GetMapping("/ai-status")
    public AiStatus aiStatus() {
        return service.aiStatus();
    }

    @Operation(summary = "Upload a delivery note (text, image or PDF) and get a matched draft back")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DeliveryNoteView upload(@RequestPart("file") MultipartFile file) throws IOException {
        if (file.isEmpty()) {
            throw new UnprocessableException("The uploaded file is empty");
        }
        return service.ingest(new DeliveryNoteSource(file.getOriginalFilename(), file.getContentType(),
                file.getBytes()));
    }

    @Operation(summary = "Submit delivery-note text (e.g. pasted OCR output) and get a matched draft back")
    @PostMapping(path = "/text", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public DeliveryNoteView uploadText(@Valid @RequestBody TextUpload upload) {
        return service.ingest(DeliveryNoteSource.ofText(upload.text()));
    }

    @GetMapping
    public PageResponse<DeliveryNoteSummary> list(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.list(pageable);
    }

    @GetMapping("/{id}")
    public DeliveryNoteView get(@PathVariable long id) {
        return service.get(id);
    }

    @Operation(summary = "Review step: link a line to a catalogue part, or clear the link")
    @PutMapping("/{id}/lines/{lineId}")
    public DeliveryNoteView assign(@PathVariable long id, @PathVariable long lineId,
                                   @RequestBody LineAssignment assignment) {
        return service.assign(id, lineId, assignment.partId());
    }

    @Operation(summary = "Book the reviewed note into stock")
    @PostMapping("/{id}/confirm")
    public DeliveryNoteView confirm(@PathVariable long id, Authentication authentication) {
        return service.confirm(id, authentication.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discard(@PathVariable long id) {
        service.discard(id);
    }
}
