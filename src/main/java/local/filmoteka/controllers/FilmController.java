package local.filmoteka.controllers;

import local.filmoteka.dao.DiskRent;
import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmDisk;
import local.filmoteka.repositories.DiskRentRepository;
import local.filmoteka.repositories.FilmDiskRepository;
import local.filmoteka.repositories.FilmRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Controller
public class FilmController
{
    private final FilmRepository filmRepository;

    private final FilmDiskRepository filmDiskRepository;

    private final DiskRentRepository diskRentRepository;

    public FilmController(FilmRepository filmRepository, FilmDiskRepository filmDiskRepository,
                          DiskRentRepository diskRentRepository)
    {
        this.filmRepository = filmRepository;
        this.filmDiskRepository = filmDiskRepository;
        this.diskRentRepository = diskRentRepository;
    }

    @GetMapping("/")
    public String index(@RequestParam Optional<String> search, @RequestParam Optional<Integer> page, Model model)
    {
        final int currentPage = page.orElse(1);
        PageRequest pagination = PageRequest.of(currentPage - 1, 20, Sort.by("title").ascending());
        Page<Film> filmsList;

        if (search.isPresent()) {
            final String searchLike = "%" + search.get() + "%";
            filmsList = filmRepository.findAllBySearch(searchLike, pagination);
        } else {
            filmsList = filmRepository.findAll(pagination);
        }

        model.addAttribute("films", filmsList.getContent());

        List<Integer> pages = new ArrayList<>(filmsList.getTotalPages());

        for (int i = 1; i <= filmsList.getTotalPages(); i++) {
            pages.add(i);
        }

        if (!pages.isEmpty()) {
            pages = pages.subList(Math.max(currentPage - 3, 0), Math.min(currentPage + 2, pages.size()));
        }

        model.addAttribute("pages", pages);
        model.addAttribute("maxPages", pages.size() > 0 ? Collections.max(pages) : 0);
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("total", filmsList.getTotalElements());
        model.addAttribute("search", search.orElse(""));

        return "film/list";
    }

    @GetMapping("/film/add")
    public String add(Film film)
    {
        return "film/add";
    }

    @PostMapping("/film/create")
    public String create(@Validated Film film, BindingResult result, @RequestParam(required = false) Integer diskNumber)
    {
        if (result.hasErrors()) {
            return "film/add";
        }

        filmRepository.save(film);
        saveDisk(film, diskNumber);
        return "redirect:/";
    }

    @GetMapping("/film/{id}")
    public String view(@PathVariable Integer id, Model model)
    {
        Film film = findFilm(id);
        model.addAttribute("film", film);
        model.addAttribute("rent", activeRent(film).orElse(null));
        return "film/view";
    }

    @GetMapping("/film/{id}/edit")
    public String edit(@PathVariable Integer id, Model model)
    {
        Film film = findFilm(id);
        model.addAttribute("film", film);
        model.addAttribute("diskNumber", firstDiskNumber(film));
        return "film/edit";
    }

    @PostMapping("/film/{id}/update")
    public String update(@PathVariable Integer id, @Validated Film film, BindingResult result,
                         @RequestParam(required = false) Integer diskNumber)
    {
        if (result.hasErrors()) {
            film.setId(id);
            return "film/edit";
        }

        film.setId(id);
        filmRepository.save(film);
        saveDisk(film, diskNumber);
        return "redirect:/film/" + id;
    }

    @GetMapping("/film/{id}/delete")
    public String delete(@PathVariable Integer id)
    {
        findFilm(id);
        filmRepository.markDeleted(id, LocalDateTime.now());
        return "redirect:/";
    }

    private Film findFilm(Integer id)
    {
        return filmRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Film #" + id + " not found"));
    }

    private void saveDisk(Film film, Integer diskNumber)
    {
        if (diskNumber == null || diskNumber <= 0) {
            return;
        }

        List<FilmDisk> disks = filmDiskRepository.findByFilm(film);
        if (disks.isEmpty()) {
            filmDiskRepository.save(new FilmDisk(film, diskNumber));
        } else {
            FilmDisk disk = disks.get(0);
            disk.setNumber(diskNumber);
            filmDiskRepository.save(disk);
        }
    }

    private Integer firstDiskNumber(Film film)
    {
        List<FilmDisk> disks = filmDiskRepository.findByFilm(film);
        return disks.isEmpty() ? null : disks.get(0).getNumber();
    }

    private Optional<DiskRent> activeRent(Film film)
    {
        List<Integer> numbers = filmDiskRepository.findByFilm(film).stream()
                .map(FilmDisk::getNumber)
                .toList();
        return numbers.isEmpty() ? Optional.empty() : diskRentRepository.findFirstByDiskNumberIn(numbers);
    }
}
