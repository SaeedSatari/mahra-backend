package com.mahra.media.api;

import com.mahra.media.MediaPurpose;
import com.mahra.media.application.MediaService;
import com.mahra.media.application.MediaViews.MediaView;
import com.mahra.media.application.MediaViews.UploadInstruction;
import com.mahra.shared.exception.ErrorType;
import com.mahra.shared.exception.MahraException;
import com.mahra.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/media")
@Tag(name = "Media")
class MediaController {
    private static final Set<String> UPLOAD_ROLES = Set.of("SELLER", "SELLER_STAFF", "ADMIN", "SUPER_ADMIN");

    private final MediaService media;

    MediaController(MediaService media) {
        this.media = media;
    }

    record InitUploadRequest(@NotBlank @Size(max = 200) String filename, @NotBlank @Size(max = 100) String contentType,
                             @Min(1) long sizeBytes, @NotNull MediaPurpose purpose) {}

    @PostMapping("/uploads")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Start an upload",
            description = "Returns a presigned URL. PUT the file to it with the returned headers, then call /complete.")
    UploadInstruction init(@Valid @RequestBody InitUploadRequest r) {
        requireUploadRole();
        return media.initUpload(CurrentUser.id(), r.filename(), r.contentType(), r.sizeBytes(), r.purpose());
    }

    @PostMapping("/{mediaId}/complete")
    @Operation(summary = "Verify the uploaded file and make it usable")
    MediaView complete(@PathVariable UUID mediaId) {
        requireUploadRole();
        return media.complete(CurrentUser.id(), mediaId);
    }

    @GetMapping("/{mediaId}")
    MediaView get(@PathVariable UUID mediaId) {
        return media.get(CurrentUser.id(), mediaId);
    }

    @DeleteMapping("/{mediaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable UUID mediaId) {
        media.delete(CurrentUser.id(), mediaId);
    }

    private static void requireUploadRole() {
        if (CurrentUser.roles().stream().noneMatch(UPLOAD_ROLES::contains)) {
            throw new MahraException(ErrorType.FORBIDDEN, "FORBIDDEN", "Only sellers and their staff can upload listing media.");
        }
    }
}
