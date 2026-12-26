package local.filmoteka.repositories;

import local.filmoteka.dao.Film;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface FilmRepository extends JpaRepository<Film, Integer>
{
    @Query("select f from Film f where f.title like :search or concat('', f.year) like :search or concat('', f.diskNumber) like :search or f.genre like :search or f.director like :search or f.role like :search")
    Page<Film> findAllBySearch(String search, Pageable pageable);

    Page<Film> findAllByDiskNumber(Integer diskNumber, Pageable pageable);
}
