package com.shzm.song.api;

import com.shzm.album.domain.Album;
import com.shzm.album.dto.AlbumDto;
import com.shzm.album.repository.AlbumRepository;
import com.shzm.artist.domain.Artist;
import com.shzm.artist.dto.ArtistDto;
import com.shzm.artist.repository.ArtistRepository;
import com.shzm.common.exception.ResourceNotFoundException;
import com.shzm.song.dto.SongDetailDto;
import com.shzm.song.service.SongService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class SongController {

    private final SongService songService;
    private final AlbumRepository albumRepository;
    private final ArtistRepository artistRepository;

    public SongController(SongService songService,
                          AlbumRepository albumRepository,
                          ArtistRepository artistRepository) {
        this.songService = songService;
        this.albumRepository = albumRepository;
        this.artistRepository = artistRepository;
    }

    @GetMapping("/songs/{id}")
    public ResponseEntity<SongDetailDto> getSong(@PathVariable("id") UUID id) {
        return ResponseEntity.ok(songService.getSongDetailByPublicId(id));
    }

    @GetMapping("/albums/{id}")
    public ResponseEntity<AlbumDto> getAlbum(@PathVariable("id") UUID id) {
        Album album = albumRepository.findByPublicId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Album not found with ID: " + id));
        return ResponseEntity.ok(AlbumDto.from(album));
    }

    @GetMapping("/artists/{id}")
    public ResponseEntity<ArtistDto> getArtist(@PathVariable("id") UUID id) {
        Artist artist = artistRepository.findByPublicId(id)
                .orElseThrow(() -> new ResourceNotFoundException("Artist not found with ID: " + id));
        return ResponseEntity.ok(ArtistDto.from(artist));
    }
}
