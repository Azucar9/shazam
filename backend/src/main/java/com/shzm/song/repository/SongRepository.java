package com.shzm.song.repository;

import com.shzm.song.domain.Song;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface SongRepository extends CrudRepository<Song, Long> {

    @Query("SELECT * FROM songs WHERE public_id = :publicId")
    Optional<Song> findByPublicId(@Param("publicId") UUID publicId);

    @Query("SELECT * FROM songs WHERE album_id = :albumId ORDER BY id ASC")
    List<Song> findByAlbumId(@Param("albumId") Long albumId);

    @Query("SELECT * FROM songs ORDER BY id DESC LIMIT :limit OFFSET :offset")
    List<Song> findAllPaged(@Param("limit") int limit, @Param("offset") long offset);

    @Query("SELECT COUNT(*) FROM songs")
    long countAll();

    @Query("SELECT * FROM songs WHERE audio_storage_key IS NOT NULL AND fingerprint_status = 'READY'")
    List<Song> findAllWithStoredAudioReady();
}
