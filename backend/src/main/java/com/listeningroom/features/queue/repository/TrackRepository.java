package com.listeningroom.features.queue.repository;

import com.listeningroom.features.queue.entity.Track;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface TrackRepository extends JpaRepository<Track, UUID> {

    List<Track> findByAvailableTrueOrderByTitleAsc();

    @Query("""
            SELECT t FROM Track t
            WHERE t.available = true
              AND (LOWER(t.title) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(t.artist) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY t.title ASC
            """)
    List<Track> searchAvailable(@Param("q") String query);
}
