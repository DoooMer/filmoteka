package local.filmoteka.dao;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "disk_rents")
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
public class DiskRent
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "disk_number", nullable = false)
    private Integer diskNumber;

    @Column(nullable = false)
    private String whom;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
