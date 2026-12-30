package local.filmoteka.repositories;

import local.filmoteka.dao.Playlist;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PlaylistRepository extends JpaRepository<Playlist, Integer>
{
    @Query("select p from Playlist p where p.deletedAt is null order by lower(p.title), p.id")
    List<Playlist> findAllActiveOrderByTitle();

    Optional<Playlist> findByIdAndDeletedAtIsNull(Integer id);
}
