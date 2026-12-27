package local.filmoteka.repositories;

import local.filmoteka.dao.Playlist;
import local.filmoteka.dao.PlaylistFilm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PlaylistFilmRepository extends JpaRepository<PlaylistFilm, Integer>
{
    List<PlaylistFilm> findByPlaylist(Playlist playlist);
}
