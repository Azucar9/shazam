package com.shzm.album.repository;

import com.shzm.album.domain.Album;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AlbumRepository extends CrudRepository<Album, Long> {

    @Query("SELECT * FROM albums WHERE public_id = :publicId")
    Optional<Album> findByPublicId(@Param("publicId") UUID publicId);

    @Query("SELECT * FROM albums WHERE LOWER(title) = LOWER(:title) LIMIT 1")
    Optional<Album> findByTitleIgnoreCase(@Param("title") String title);
}
