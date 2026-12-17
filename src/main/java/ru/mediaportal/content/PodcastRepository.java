package ru.mediaportal.content;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface PodcastRepository extends JpaRepository<Podcast, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Podcast p where p.id = :id")
    Optional<Podcast> findForUpdate(@Param("id") long id);
}
