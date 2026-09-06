package com.shzm.song.repository;

import com.shzm.artist.domain.Artist;
import com.shzm.song.domain.SongArtist;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SongArtistRepository extends CrudRepository<SongArtist, Long> {

    @Query("""
            SELECT a.* FROM artists a
            JOIN song_artists sa ON a.id = sa.artist_id
            WHERE sa.song_id = :songId
            ORDER BY sa.role DESC, a.id ASC
            """)
    List<Artist> findArtistsBySongId(@Param("songId") Long songId);

    @Modifying
    @Query("INSERT INTO song_artists (song_id, artist_id, role) VALUES (:songId, :artistId, :role)")
    void linkSongArtist(@Param("songId") Long songId, @Param("artistId") Long artistId, @Param("role") String role);

    @Modifying
    @Query("DELETE FROM song_artists WHERE song_id = :songId")
    void deleteBySongId(@Param("songId") Long songId);
}
