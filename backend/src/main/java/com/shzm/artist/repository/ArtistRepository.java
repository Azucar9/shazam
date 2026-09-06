package com.shzm.artist.repository;

import com.shzm.artist.domain.Artist;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ArtistRepository extends CrudRepository<Artist, Long> {

    @Query("SELECT * FROM artists WHERE public_id = :publicId")
    Optional<Artist> findByPublicId(@Param("publicId") UUID publicId);

    @Query("SELECT * FROM artists WHERE LOWER(name) = LOWER(:name)")
    Optional<Artist> findByNameIgnoreCase(@Param("name") String name);
}
