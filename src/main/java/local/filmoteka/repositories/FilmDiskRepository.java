package local.filmoteka.repositories;

import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmDisk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FilmDiskRepository extends JpaRepository<FilmDisk, Integer>
{
    List<FilmDisk> findByFilm(Film film);

    @Query("select d.number as number, count(distinct d.film.id) as filmCount from FilmDisk d group by d.number order by d.number")
    List<DiskSummary> findDiskSummaries();

    interface DiskSummary {
        Integer getNumber();
        Long getFilmCount();
    }
}
