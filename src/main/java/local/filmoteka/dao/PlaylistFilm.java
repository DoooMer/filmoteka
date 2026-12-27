package local.filmoteka.dao;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "playlist_films")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class PlaylistFilm
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "playlist_id", nullable = false)
    private Playlist playlist;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "film_id", nullable = false)
    private Film film;
}
