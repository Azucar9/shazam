package com.shzm.ingestion.service;

import com.shzm.album.domain.Album;
import com.shzm.album.repository.AlbumRepository;
import com.shzm.artist.domain.Artist;
import com.shzm.artist.repository.ArtistRepository;
import com.shzm.audio.AudioValidator;
import com.shzm.common.exception.ResourceNotFoundException;
import com.shzm.ingestion.api.dto.CreateSongResponse;
import com.shzm.ingestion.domain.IngestionJob;
import com.shzm.ingestion.repository.IngestionJobRepository;
import com.shzm.song.domain.FingerprintStatus;
import com.shzm.song.domain.Song;
import com.shzm.song.repository.SongArtistRepository;
import com.shzm.song.repository.SongRepository;
import com.shzm.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;

@Service
public class IngestionJobService {

    private static final Logger log = LoggerFactory.getLogger(IngestionJobService.class);

    private final SongRepository songRepository;
    private final ArtistRepository artistRepository;
    private final AlbumRepository albumRepository;
    private final SongArtistRepository songArtistRepository;
    private final IngestionJobRepository ingestionJobRepository;
    private final StorageService storageService;
    private final AudioValidator audioValidator;

    private static final long MAX_INGESTION_AUDIO_SIZE = 50L * 1024L * 1024L; // 50 MB for full song tracks

    public IngestionJobService(SongRepository songRepository,
                               ArtistRepository artistRepository,
                               AlbumRepository albumRepository,
                               SongArtistRepository songArtistRepository,
                               IngestionJobRepository ingestionJobRepository,
                               StorageService storageService,
                               AudioValidator audioValidator) {
        this.songRepository = songRepository;
        this.artistRepository = artistRepository;
        this.albumRepository = albumRepository;
        this.songArtistRepository = songArtistRepository;
        this.ingestionJobRepository = ingestionJobRepository;
        this.storageService = storageService;
        this.audioValidator = audioValidator;
    }

    @Transactional
    public CreateSongResponse submitSongIngestion(MultipartFile audioFile,
                                                 String title,
                                                 String artistName,
                                                 String albumTitle,
                                                 String artworkUrl) throws IOException {

        // Validate audio file
        try (InputStream checkStream = new BufferedInputStream(audioFile.getInputStream())) {
            audioValidator.validateAudioStream(checkStream, audioFile.getSize(), MAX_INGESTION_AUDIO_SIZE);
        }

        // Store original audio file in object storage using unique key
        String storageKey = "songs/" + UUID.randomUUID() + "-" + sanitizeFileName(audioFile.getOriginalFilename());
        try (InputStream uploadStream = audioFile.getInputStream()) {
            storageService.store(storageKey, uploadStream, audioFile.getSize(), audioFile.getContentType());
        }

        // Resolve or create Artist
        Artist artist = artistRepository.findByNameIgnoreCase(artistName.trim())
                .orElseGet(() -> artistRepository.save(Artist.create(artistName.trim())));

        // Resolve or create Album if title provided
        Long albumId = null;
        if (albumTitle != null && !albumTitle.isBlank()) {
            Album album = albumRepository.findByTitleIgnoreCase(albumTitle.trim())
                    .orElseGet(() -> albumRepository.save(Album.create(albumTitle.trim(), artworkUrl, null)));
            albumId = album.id();
        }

        // Create Song with status PENDING
        Song song = Song.create(title.trim(), albumId, null, storageKey);
        Song savedSong = songRepository.save(song);

        // Link primary artist
        songArtistRepository.linkSongArtist(savedSong.id(), artist.id(), "PRIMARY");

        // Create Ingestion Job
        IngestionJob job = IngestionJob.create(savedSong.id());
        IngestionJob savedJob = ingestionJobRepository.save(job);

        log.info("Created song ingestion job id={} for song '{}' (id={})",
                savedJob.id(), savedSong.title(), savedSong.publicId());

        return new CreateSongResponse(
                savedSong.publicId(),
                savedJob.id(),
                "PENDING",
                "Song uploaded successfully. Audio processing queued."
        );
    }

    @Transactional
    public IngestionJob reprocessSong(UUID songPublicId) {
        Song song = songRepository.findByPublicId(songPublicId)
                .orElseThrow(() -> new ResourceNotFoundException("Song not found with ID: " + songPublicId));

        songRepository.save(song.withStatusAndCount(FingerprintStatus.PENDING, song.fingerprintCount(), song.durationMs()));

        IngestionJob newJob = IngestionJob.create(song.id());
        return ingestionJobRepository.save(newJob);
    }

    private String sanitizeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "audio.tmp";
        }
        return fileName.replaceAll("[^a-zA-Z0-9.-]", "_");
    }
}
