package com.shzm.history.repository;

import com.shzm.history.domain.RecognitionHistory;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface RecognitionHistoryRepository extends CrudRepository<RecognitionHistory, Long> {

    @Query("SELECT * FROM recognition_history WHERE public_id = :publicId LIMIT 1")
    Optional<RecognitionHistory> findByPublicId(@Param("publicId") UUID publicId);

    @Query("""
            SELECT * FROM recognition_history
            WHERE user_id = :userId
            ORDER BY recognized_at DESC
            LIMIT :limit OFFSET :offset
            """)
    List<RecognitionHistory> findByUserIdPaged(
            @Param("userId") Long userId,
            @Param("limit") int limit,
            @Param("offset") long offset
    );

    @Query("SELECT COUNT(*) FROM recognition_history WHERE user_id = :userId")
    long countByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(*) FROM recognition_history WHERE user_id = :userId AND status = 'MATCHED'")
    long countMatchedByUserId(@Param("userId") Long userId);

    @Query("SELECT COUNT(*) > 0 FROM recognition_history WHERE user_id = :userId AND song_id = :songId")
    boolean existsByUserIdAndSongId(@Param("userId") Long userId, @Param("songId") Long songId);

    @Query("""
            SELECT a.name
            FROM recognition_history rh
            JOIN songs s ON rh.song_id = s.id
            JOIN song_artists sa ON s.id = sa.song_id
            JOIN artists a ON sa.artist_id = a.id
            WHERE rh.user_id = :userId AND rh.status = 'MATCHED'
            GROUP BY a.name
            ORDER BY COUNT(*) DESC
            LIMIT 1
            """)
    Optional<String> findTopArtistByUserId(@Param("userId") Long userId);
}
