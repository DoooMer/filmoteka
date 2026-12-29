package local.filmoteka.repositories;

import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FilmLinkRepository extends JpaRepository<FilmLink, Integer>
{
    List<FilmLink> findByFilmOrderByIdAsc(Film film);
}
