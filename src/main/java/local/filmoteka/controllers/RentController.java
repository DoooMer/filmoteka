package local.filmoteka.controllers;

import local.filmoteka.dao.DiskRent;
import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmDisk;
import local.filmoteka.repositories.DiskRentRepository;
import local.filmoteka.repositories.FilmDiskRepository;
import local.filmoteka.repositories.FilmRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@RequestMapping("/film")
@Controller
public class RentController
{
    private final FilmRepository filmRepository;

    private final FilmDiskRepository filmDiskRepository;

    private final DiskRentRepository diskRentRepository;

    public RentController(FilmRepository filmRepository, FilmDiskRepository filmDiskRepository,
                          DiskRentRepository diskRentRepository)
    {
        this.filmRepository = filmRepository;
        this.filmDiskRepository = filmDiskRepository;
        this.diskRentRepository = diskRentRepository;
    }

    @GetMapping("/{id}/rent")
    public String view(@PathVariable Integer id, Model model)
    {
        Film film = findFilm(id);
        Integer diskNumber = firstDiskNumber(film);
        Optional<DiskRent> existing = diskRentRepository.findByDiskNumber(diskNumber);
        if (existing.isPresent()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Disk " + diskNumber + " already rented to " + existing.get().getWhom() + ".");
        }

        DiskRent rent = new DiskRent();
        rent.setDiskNumber(diskNumber);
        model.addAttribute("film", film);
        model.addAttribute("rent", rent);

        return "rent/add";
    }

    @PostMapping("/{film_id}/rent")
    public String create(@PathVariable("film_id") Integer id, @ModelAttribute DiskRent rent, BindingResult result)
    {
        Film film = findFilm(id);
        Integer diskNumber = firstDiskNumber(film);
        if (diskRentRepository.findByDiskNumber(diskNumber).isPresent()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Disk " + diskNumber + " already rented.");
        }

        if (result.hasErrors()) {
            return "rent/add";
        }

        rent.setDiskNumber(diskNumber);
        rent.setCreatedAt(LocalDateTime.now());
        diskRentRepository.save(rent);

        return "redirect:/film/" + id;
    }

    @GetMapping("/{film_id}/rent/back")
    public String back(@PathVariable("film_id") Integer id)
    {
        Film film = findFilm(id);
        List<Integer> numbers = filmDiskRepository.findByFilm(film).stream()
                .map(FilmDisk::getNumber)
                .toList();
        Optional<DiskRent> rent = numbers.isEmpty()
                ? Optional.empty()
                : diskRentRepository.findFirstByDiskNumberIn(numbers);

        if (rent.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Disk not rented yet.");
        }

        diskRentRepository.delete(rent.get());

        return "redirect:/film/" + id;
    }

    private Film findFilm(Integer id)
    {
        return filmRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Film #" + id + " not found"));
    }

    private Integer firstDiskNumber(Film film)
    {
        List<FilmDisk> disks = filmDiskRepository.findByFilm(film);
        if (disks.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Film #" + film.getId() + " has no disk.");
        }
        return disks.get(0).getNumber();
    }
}
