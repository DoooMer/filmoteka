package local.filmoteka.dao;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "film_links")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class FilmLink extends Auditable
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "film_id", nullable = false)
    private Film film;

    @Column(nullable = false)
    private String link;

    private String title;

    public FilmLink(Film film, String link, String title)
    {
        this.film = film;
        this.link = link;
        this.title = title;
    }
}
