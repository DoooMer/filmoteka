package local.filmoteka.dao;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "film_disks")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class FilmDisk extends Auditable
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "film_id", nullable = false)
    private Film film;

    @Column(nullable = false)
    private Integer number;

    public FilmDisk(Film film, Integer number)
    {
        this.film = film;
        this.number = number;
    }
}
