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
            where lower(f.title) like lower(concat('%', :query, '%'))
               or lower(f.titleOrigin) like lower(concat('%', :query, '%'))
               or concat('', f.releaseYear) like concat('%', :query, '%')
               or lower(f.genre) like lower(concat('%', :query, '%'))
               or lower(f.director) like lower(concat('%', :query, '%'))
               or lower(cast(f.actors as string)) like lower(concat('%', :query, '%'))
               or lower(f.coverImageUrl) like lower(concat('%', :query, '%'))
               or (:diskNumber is not null and exists (
                   select d from FilmDisk d where d.film = f and d.number = :diskNumber
               ))
            """)
    Page<Film> findAllByTextOrDiskNumber(@Param("query") String query,
                                        @Param("diskNumber") Integer diskNumber,
                                        Pageable pageable);

    default Page<Film> findAllBySearch(String query, Pageable pageable)
    {
        String text = query == null ? "" : query.trim();
        if (text.isEmpty())
        {
            return Page.empty(pageable);
        }
        return findAllByTextOrDiskNumber(text, parseDiskNumber(text), pageable);
    }

    private static Integer parseDiskNumber(String text)
    {
        try
        {
            return Integer.valueOf(text);
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    @Query(value = "select distinct f from Film f join f.disks d where d.number = :diskNumber",
            countQuery = "select count(distinct f) from Film f join f.disks d where d.number = :diskNumber")
    Page<Film> findAllByDiskNumber(Integer diskNumber, Pageable pageable);

    @Transactional
    @Modifying
    @Query("update Film f set f.deletedAt = :deletedAt where f.id = :id")
    void markDeleted(@Param("id") Integer id, @Param("deletedAt") LocalDateTime deletedAt);
}
