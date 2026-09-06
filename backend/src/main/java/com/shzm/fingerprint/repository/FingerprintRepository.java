package com.shzm.fingerprint.repository;

import com.shzm.fingerprint.domain.FingerprintMatch;
import com.shzm.fingerprint.domain.FingerprintRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Array;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

@Repository
public class FingerprintRepository {

    private static final Logger log = LoggerFactory.getLogger(FingerprintRepository.class);

    private final JdbcTemplate jdbcTemplate;

    public FingerprintRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final String BATCH_INSERT_SQL = """
            INSERT INTO song_fingerprints (hash, song_id, time_offset)
            VALUES (?, ?, ?)
            """;

    private static final String DELETE_BY_SONG_ID_SQL = """
            DELETE FROM song_fingerprints WHERE song_id = ?
            """;

    private static final String RECOGNIZE_LOOKUP_SQL = """
            SELECT sf.song_id, sf.time_offset AS db_time_offset,
                   q.query_offset AS query_time_offset
            FROM unnest(?, ?) AS q(query_hash, query_offset)
            CROSS JOIN LATERAL (
                SELECT song_id, time_offset
                FROM song_fingerprints
                WHERE hash = q.query_hash
                OFFSET 0
            ) sf
            """;

    public void deleteBySongId(Long songId) {
        jdbcTemplate.update(DELETE_BY_SONG_ID_SQL, songId);
    }

    public void batchInsert(List<FingerprintRecord> records) {
        if (records == null || records.isEmpty()) {
            return;
        }

        int batchSize = 500;
        jdbcTemplate.batchUpdate(BATCH_INSERT_SQL, records, batchSize, (ps, argument) -> {
            ps.setInt(1, argument.hash());
            ps.setLong(2, argument.songId());
            ps.setInt(3, argument.timeOffset());
        });
    }

    public List<FingerprintMatch> findMatches(Integer[] queryHashes, Integer[] queryOffsets) {
        if (queryHashes == null || queryHashes.length == 0 || queryOffsets == null || queryOffsets.length == 0) {
            return List.of();
        }

        return jdbcTemplate.execute((Connection connection) -> {
            List<FingerprintMatch> matches = new ArrayList<>();

            Array hashArray = null;
            Array offsetArray = null;
            try {
                hashArray = connection.createArrayOf("integer", queryHashes);
                offsetArray = connection.createArrayOf("integer", queryOffsets);

                try (PreparedStatement stmt = connection.prepareStatement(RECOGNIZE_LOOKUP_SQL)) {
                    stmt.setArray(1, hashArray);
                    stmt.setArray(2, offsetArray);

                    try (ResultSet rs = stmt.executeQuery()) {
                        while (rs.next()) {
                            long songId = rs.getLong("song_id");
                            int dbOffset = rs.getInt("db_time_offset");
                            int queryOffset = rs.getInt("query_time_offset");
                            matches.add(new FingerprintMatch(songId, dbOffset, queryOffset));
                        }
                    }
                }
            } finally {
                if (hashArray != null) {
                    try {
                        hashArray.free();
                    } catch (SQLException ignored) {}
                }
                if (offsetArray != null) {
                    try {
                        offsetArray.free();
                    } catch (SQLException ignored) {}
                }
            }

            return matches;
        });
    }
}
