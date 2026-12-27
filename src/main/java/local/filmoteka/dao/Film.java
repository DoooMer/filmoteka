package local.filmoteka.dao;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLRestriction;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "films")
@SQLRestriction("deleted_at is null")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class Film extends Auditable
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(nullable = false)
    private String title;

    @Column(name = "title_origin")
    private String titleOrigin;

    @Column(name = "release_year")
    private Integer releaseYear;

    private String genre;

    private String director;

    @Lob
    private String actors;

    @Column(name = "cover_image_url")
    private String coverImageUrl;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @OneToMany(mappedBy = "film", fetch = FetchType.LAZY)
    private Set<FilmDisk> disks = new HashSet<>();

    @OneToMany(mappedBy = "film", fetch = FetchType.LAZY)
    private Set<FilmLink> links = new HashSet<>();
}
