package com.shzm.song.service;

import com.shzm.album.domain.Album;
import com.shzm.album.dto.AlbumDto;
import com.shzm.album.repository.AlbumRepository;
import com.shzm.artist.domain.Artist;
import com.shzm.artist.dto.ArtistDto;
import com.shzm.artist.repository.ArtistRepository;
import com.shzm.common.exception.ResourceNotFoundException;
import com.shzm.song.domain.Song;
import com.shzm.song.dto.SongDetailDto;
import com.shzm.song.dto.SongDto;
import com.shzm.song.repository.SongArtistRepository;
import com.shzm.song.repository.SongRepository;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class SongService {

    private final SongRepository songRepository;
    private final ArtistRepository artistRepository;
    private final AlbumRepository albumRepository;
    private final SongArtistRepository songArtistRepository;

    public SongService(SongRepository songRepository,
                       ArtistRepository artistRepository,
                       AlbumRepository albumRepository,
                       SongArtistRepository songArtistRepository) {
        this.songRepository = songRepository;
        this.artistRepository = artistRepository;
        this.albumRepository = albumRepository;
        this.songArtistRepository = songArtistRepository;
    }

    public SongDto getSongDtoById(Long songId) {
        Song song = songRepository.findById(songId)
                .orElseThrow(() -> new ResourceNotFoundException("Song not found with ID: " + songId));
        return toSongDto(song);
    }

    public SongDto getSongDtoByPublicId(UUID publicId) {
        Song song = songRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Song not found with ID: " + publicId));
        return toSongDto(song);
    }

    public SongDetailDto getSongDetailByPublicId(UUID publicId) {
        Song song = songRepository.findByPublicId(publicId)
                .orElseThrow(() -> new ResourceNotFoundException("Song not found with ID: " + publicId));

        List<Artist> artists = songArtistRepository.findArtistsBySongId(song.id());
        List<ArtistDto> artistDtos = artists.stream().map(ArtistDto::from).toList();

        Album album = null;
        if (song.albumId() != null) {
            album = albumRepository.findById(song.albumId()).orElse(null);
        }

        return new SongDetailDto(
                song.publicId(),
                song.title(),
                artistDtos,
                AlbumDto.from(album),
                song.durationMs(),
                song.fingerprintStatus(),
                song.fingerprintCount(),
                song.createdAt()
        );
    }

    public SongDto toSongDto(Song song) {
        List<Artist> artists = songArtistRepository.findArtistsBySongId(song.id());
        String artistNames = artists.isEmpty() ? "Unknown Artist" :
                artists.stream().map(Artist::name).collect(Collectors.joining(", "));

        String albumTitle = null;
        String artworkUrl = null;
        if (song.albumId() != null) {
            Album album = albumRepository.findById(song.albumId()).orElse(null);
            if (album != null) {
                albumTitle = album.title();
                artworkUrl = album.artworkUrl();
            }
        }

        return new SongDto(
                song.publicId(),
                song.title(),
                artistNames,
                albumTitle,
                artworkUrl,
                song.durationMs(),
                song.fingerprintStatus()
        );
    }
}
