package local.filmoteka.repositories;

import local.filmoteka.dao.DiskRent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DiskRentRepository extends JpaRepository<DiskRent, Integer>
{
    Optional<DiskRent> findByDiskNumber(Integer diskNumber);

    Optional<DiskRent> findFirstByDiskNumberIn(Collection<Integer> diskNumbers);

    List<DiskRent> findByDiskNumberIn(Collection<Integer> diskNumbers);
}
