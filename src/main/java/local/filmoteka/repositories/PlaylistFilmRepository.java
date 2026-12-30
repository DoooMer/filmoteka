package local.filmoteka.repositories;

import local.filmoteka.dao.Playlist;
import local.filmoteka.dao.PlaylistFilm;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public interface PlaylistFilmRepository extends JpaRepository<PlaylistFilm, Integer>
{
    List<PlaylistFilm> findByPlaylist(Playlist playlist);

    @Query("""
            select pf.playlist.id, count(distinct f.id)
            from PlaylistFilm pf
            join pf.film f
            where pf.playlist in :playlists and f.deletedAt is null
            group by pf.playlist.id
            """)
    List<Object[]> countFilmsByPlaylists(@Param("playlists") List<Playlist> playlists);

    @Query("""
            select pf
            from PlaylistFilm pf
            join fetch pf.film f
            left join fetch f.disks
            where pf.playlist.id = :playlistId and f.deletedAt is null
            order by lower(f.title), f.id
            """)
    List<PlaylistFilm> findActiveItemsByPlaylistId(@Param("playlistId") Integer playlistId);

    @Transactional
    @Modifying
    @Query("delete from PlaylistFilm pf where pf.playlist.id = :playlistId and pf.film.id = :filmId")
    void deleteByPlaylistIdAndFilmId(@Param("playlistId") Integer playlistId, @Param("filmId") Integer filmId);

    boolean existsByPlaylistIdAndFilmId(Integer playlistId, Integer filmId);
}
