package com.shzm.ingestion.api;

import com.shzm.common.dto.PageResponse;
import com.shzm.common.exception.ResourceNotFoundException;
import com.shzm.ingestion.api.dto.CreateSongResponse;
import com.shzm.ingestion.api.dto.IngestionJobDto;
import com.shzm.ingestion.domain.IngestionJob;
import com.shzm.ingestion.repository.IngestionJobRepository;
import com.shzm.ingestion.service.IngestionJobService;
import com.shzm.song.domain.Song;
import com.shzm.song.dto.SongDto;
import com.shzm.song.repository.SongRepository;
import com.shzm.song.service.SongService;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin")
public class AdminSongController {

    private final IngestionJobService ingestionJobService;
    private final IngestionJobRepository jobRepository;
    private final SongRepository songRepository;
    private final SongService songService;

    public AdminSongController(IngestionJobService ingestionJobService,
                               IngestionJobRepository jobRepository,
                               SongRepository songRepository,
                               SongService songService) {
        this.ingestionJobService = ingestionJobService;
        this.jobRepository = jobRepository;
        this.songRepository = songRepository;
        this.songService = songService;
    }

    @PostMapping(value = "/songs", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CreateSongResponse> uploadSong(
            @RequestParam("audio") MultipartFile audioFile,
            @RequestParam("title") String title,
            @RequestParam("artist") String artist,
            @RequestParam(value = "album", required = false) String album,
            @RequestParam(value = "artworkUrl", required = false) String artworkUrl) throws IOException {

        CreateSongResponse response = ingestionJobService.submitSongIngestion(
                audioFile, title, artist, album, artworkUrl
        );

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @GetMapping("/jobs/{id}")
    public ResponseEntity<IngestionJobDto> getJobStatus(@PathVariable("id") Long id) {
        IngestionJob job = jobRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ingestion job not found with ID: " + id));

        return ResponseEntity.ok(IngestionJobDto.from(job));
    }

    @PostMapping("/songs/{id}/process")
    public ResponseEntity<IngestionJobDto> reprocessSong(@PathVariable("id") UUID songId) {
        IngestionJob job = ingestionJobService.reprocessSong(songId);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(IngestionJobDto.from(job));
    }

    @GetMapping("/songs")
    public ResponseEntity<PageResponse<SongDto>> listSongs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        long totalElements = songRepository.countAll();
        List<Song> songs = songRepository.findAllPaged(size, (long) page * size);
        List<SongDto> dtos = songs.stream().map(songService::toSongDto).toList();

        return ResponseEntity.ok(PageResponse.of(dtos, page, size, totalElements));
    }
}
