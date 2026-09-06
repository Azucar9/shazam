package com.shzm.recognition.api;

import com.shzm.common.dto.PageResponse;
import com.shzm.common.exception.ResourceNotFoundException;
import com.shzm.history.domain.RecognitionHistory;
import com.shzm.history.repository.RecognitionHistoryRepository;
import com.shzm.recognition.api.dto.RecognitionHistoryDto;
import com.shzm.recognition.api.dto.RecognitionResponse;
import com.shzm.recognition.api.dto.SyncHistoryRequest;
import com.shzm.recognition.api.dto.SyncHistoryResponse;
import com.shzm.recognition.application.RecognitionService;
import com.shzm.security.UserPrincipal;
import com.shzm.song.domain.Song;
import com.shzm.song.dto.SongDto;
import com.shzm.song.repository.SongRepository;
import com.shzm.song.service.SongService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/recognitions")
public class RecognitionController {

    private final RecognitionService recognitionService;
    private final RecognitionHistoryRepository historyRepository;
    private final SongService songService;
    private final SongRepository songRepository;

    private static final long MAX_RECOGNITION_AUDIO_SIZE = 10L * 1024L * 1024L; // 10 MB limit for ambient snippets

    public RecognitionController(RecognitionService recognitionService,
                                 RecognitionHistoryRepository historyRepository,
                                 SongService songService,
                                 SongRepository songRepository) {
        this.recognitionService = recognitionService;
        this.historyRepository = historyRepository;
        this.songService = songService;
        this.songRepository = songRepository;
    }

    @PostMapping("/history/sync")
    public ResponseEntity<SyncHistoryResponse> syncHistory(
            @RequestBody SyncHistoryRequest request,
            @AuthenticationPrincipal UserPrincipal userPrincipal) {

        if (request == null || request.items() == null || request.items().isEmpty()) {
            return ResponseEntity.ok(new SyncHistoryResponse(0, 0));
        }

        int syncedCount = 0;
        for (SyncHistoryRequest.SyncHistoryItemDto item : request.items()) {
            if (item.songId() == null || item.songId().isBlank()) {
                continue;
            }

            Song song = null;
            try {
                UUID publicId = UUID.fromString(item.songId());
                song = songRepository.findByPublicId(publicId).orElse(null);
            } catch (IllegalArgumentException ex) {
                try {
                    Long id = Long.parseLong(item.songId());
                    song = songRepository.findById(id).orElse(null);
                } catch (NumberFormatException ignored) {}
            }

            if (song != null) {
                if (!historyRepository.existsByUserIdAndSongId(userPrincipal.id(), song.id())) {
                    RecognitionHistory history = new RecognitionHistory(
                            null,
                            UUID.randomUUID(),
                            userPrincipal.id(),
                            song.id(),
                            "MATCHED",
                            item.confidence() != null ? item.confidence() : 1.0f,
                            item.recognizedAt() != null ? item.recognizedAt() : Instant.now()
                    );
                    historyRepository.save(history);
                    syncedCount++;
                }
            }
        }

        return ResponseEntity.ok(new SyncHistoryResponse(syncedCount, request.items().size()));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RecognitionResponse> recognizeSong(
            @RequestParam("audio") MultipartFile audioFile,
            @AuthenticationPrincipal UserPrincipal userPrincipal) throws IOException {

        try (InputStream inputStream = new BufferedInputStream(audioFile.getInputStream())) {
            RecognitionResponse response = recognitionService.recognize(
                    inputStream,
                    audioFile.getSize(),
                    MAX_RECOGNITION_AUDIO_SIZE,
                    userPrincipal
            );
            return ResponseEntity.ok(response);
        }
    }

    @GetMapping("/history")
    public ResponseEntity<PageResponse<RecognitionHistoryDto>> getUserHistory(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        long totalElements = historyRepository.countByUserId(userPrincipal.id());
        List<RecognitionHistory> historyList = historyRepository.findByUserIdPaged(
                userPrincipal.id(),
                size,
                (long) page * size
        );

        List<RecognitionHistoryDto> dtos = new ArrayList<>();
        for (RecognitionHistory history : historyList) {
            SongDto songDto = null;
            if (history.songId() != null) {
                try {
                    songDto = songService.getSongDtoById(history.songId());
                } catch (Exception ignored) {}
            }

            dtos.add(new RecognitionHistoryDto(
                    history.publicId(),
                    history.status(),
                    history.confidence() != null ? history.confidence().doubleValue() : null,
                    history.recognizedAt(),
                    songDto
            ));
        }

        return ResponseEntity.ok(PageResponse.of(dtos, page, size, totalElements));
    }

    @GetMapping("/{id}")
    public ResponseEntity<RecognitionHistoryDto> getRecognitionById(@PathVariable("id") UUID id) {
        RecognitionHistory history = historyRepository.findByPublicId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recognition record not found"));

        SongDto songDto = null;
        if (history.songId() != null) {
            try {
                songDto = songService.getSongDtoById(history.songId());
            } catch (Exception ignored) {}
        }

        return ResponseEntity.ok(new RecognitionHistoryDto(
                history.publicId(),
                history.status(),
                history.confidence() != null ? history.confidence().doubleValue() : null,
                history.recognizedAt(),
                songDto
        ));
    }
}
