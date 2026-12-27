package local.filmoteka.repositories;

import local.filmoteka.dao.FilmLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FilmLinkRepository extends JpaRepository<FilmLink, Integer>
{
}
