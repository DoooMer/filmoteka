package local.filmoteka.repositories;

import local.filmoteka.dao.Film;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Repository
public interface FilmRepository extends JpaRepository<Film, Integer>
{
    @Query("""
            select f from Film f
            where f.title like :search
               or concat('', f.releaseYear) like :search
               or f.genre like :search
               or f.director like :search
               or f.actors like :search
               or exists (select d from FilmDisk d where d.film = f and concat('', d.number) like :search)
            """)
    Page<Film> findAllBySearch(String search, Pageable pageable);

    @Query(value = "select distinct f from Film f join f.disks d where d.number = :diskNumber",
            countQuery = "select count(distinct f) from Film f join f.disks d where d.number = :diskNumber")
    Page<Film> findAllByDiskNumber(Integer diskNumber, Pageable pageable);

    @Transactional
    @Modifying
    @Query("update Film f set f.deletedAt = :deletedAt where f.id = :id")
    void markDeleted(@Param("id") Integer id, @Param("deletedAt") LocalDateTime deletedAt);
}
