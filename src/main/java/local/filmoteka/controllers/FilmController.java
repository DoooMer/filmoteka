package local.filmoteka.controllers;

import local.filmoteka.dao.DiskRent;
import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmDisk;
import local.filmoteka.dao.FilmLink;
import local.filmoteka.repositories.DiskRentRepository;
import local.filmoteka.repositories.FilmDiskRepository;
import local.filmoteka.repositories.FilmLinkRepository;
import local.filmoteka.repositories.FilmRepository;
import local.filmoteka.repositories.PlaylistRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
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
import java.util.stream.Collectors;

@Controller
public class FilmController
{
    private final FilmRepository filmRepository;

    private final FilmDiskRepository filmDiskRepository;

    private final DiskRentRepository diskRentRepository;

    private final FilmLinkRepository filmLinkRepository;

    private final PlaylistRepository playlistRepository;

    public FilmController(FilmRepository filmRepository, FilmDiskRepository filmDiskRepository,
                          DiskRentRepository diskRentRepository, FilmLinkRepository filmLinkRepository,
                          PlaylistRepository playlistRepository)
    {
        this.filmRepository = filmRepository;
        this.filmDiskRepository = filmDiskRepository;
        this.diskRentRepository = diskRentRepository;
        this.filmLinkRepository = filmLinkRepository;
        this.playlistRepository = playlistRepository;
    }

    @GetMapping("/")
    public String index(@RequestParam Optional<Integer> disk, @RequestParam Optional<Integer> page, Model model)
    {
        final int currentPage = page.orElse(1);
        PageRequest pagination = PageRequest.of(currentPage - 1, 20, Sort.by("title", "id").ascending());
        Page<Film> filmsList;

        if (disk.isPresent()) {
            filmsList = filmRepository.findAllByDiskNumber(disk.get(),
                    PageRequest.of(currentPage - 1, 20, Sort.by("title", "id").ascending()));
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
        model.addAttribute("disk", disk.orElse(null));


        return "film/list";
    }

    @GetMapping("/film/add")
    public String add(Model model)
    {
        return showForm(model, new Film(), "", List.of(), List.of(), null,
                "Добавление фильма", "/film/create", "/");
    }

    @Transactional
    @PostMapping("/film/create")
    public String create(@Validated Film film, BindingResult result,
                         @RequestParam(required = false) String diskNumbers,
                         @RequestParam(required = false) List<String> linkUrls,
                         @RequestParam(required = false) List<String> linkTitles,
                         Model model)
    {
        String error = formError(result, film, diskNumbers, linkTitles, linkUrls);
        if (error != null) {
            return showForm(model, film, diskNumbers, linkTitles, linkUrls, error,
                    "Добавление фильма", "/film/create", "/");
        }

        filmRepository.save(film);
        saveDisks(film, parseDiskNumbers(diskNumbers));
        saveLinks(film, linkUrls, linkTitles);
        return "redirect:/";
    }

    @GetMapping("/film/{id}")
    public String view(@PathVariable Integer id, Model model)
    {
        Film film = findFilm(id);
        model.addAttribute("film", film);
        model.addAttribute("rent", activeRent(film).orElse(null));
        model.addAttribute("playlists", playlistRepository.findAllActiveOrderByTitle());
        return "film/view";
    }

    @GetMapping("/film/{id}/edit")
    public String edit(@PathVariable Integer id, Model model)
    {
        Film film = findFilm(id);
        List<FilmLink> links = filmLinkRepository.findByFilmOrderByIdAsc(film);
        List<String> linkTitles = links.stream().map(FilmLink::getTitle).toList();
        List<String> linkUrls = links.stream().map(FilmLink::getLink).toList();

        return showForm(model, film, formatDiskNumbers(film), linkTitles, linkUrls, null,
                "Редактирование фильма", "/film/" + id + "/update", "/film/" + id);
    }

    @Transactional
    @PostMapping("/film/{id}/update")
    public String update(@PathVariable Integer id, @Validated Film film, BindingResult result,
                         @RequestParam(required = false) String diskNumbers,
                         @RequestParam(required = false) List<String> linkUrls,
                         @RequestParam(required = false) List<String> linkTitles,
                         Model model)
    {
        String formAction = "/film/" + id + "/update";
        String cancelUrl = "/film/" + id;
        String error = formError(result, film, diskNumbers, linkTitles, linkUrls);
        if (error != null) {
            film.setId(id);
            return showForm(model, film, diskNumbers, linkTitles, linkUrls, error,
                    "Редактирование фильма", formAction, cancelUrl);
        }

        film.setId(id);
        filmRepository.save(film);
        filmDiskRepository.deleteAll(filmDiskRepository.findByFilm(film));
        saveDisks(film, parseDiskNumbers(diskNumbers));
        filmLinkRepository.deleteAll(filmLinkRepository.findByFilmOrderByIdAsc(film));
        saveLinks(film, linkUrls, linkTitles);
        return "redirect:/film/" + id;
    }

    @GetMapping("/film/{id}/delete")
    public String delete(@PathVariable Integer id)
    {
        findFilm(id);
        filmRepository.markDeleted(id, LocalDateTime.now());
        return "redirect:/";
    }

    private String showForm(Model model, Film film, String diskNumbers,
                            List<String> linkTitles, List<String> linkUrls, String error,
                            String pageTitle, String formAction, String cancelUrl)
    {
        List<String> safeTitles = linkTitles == null ? List.of() : linkTitles;
        List<String> safeUrls = linkUrls == null ? List.of() : linkUrls;
        int rowCount = Math.max(1, Math.max(safeTitles.size(), safeUrls.size()));

        model.addAttribute("film", film);
        model.addAttribute("diskNumbers", diskNumbers == null ? "" : diskNumbers);
        model.addAttribute("linkTitles", safeTitles);
        model.addAttribute("linkUrls", safeUrls);
        model.addAttribute("linkRowCount", rowCount);
        model.addAttribute("error", error);
        model.addAttribute("pageTitle", pageTitle);
        model.addAttribute("formAction", formAction);
        model.addAttribute("cancelUrl", cancelUrl);
        return "film/form";
    }

    private String formError(BindingResult result, Film film, String diskNumbers,
                             List<String> linkTitles, List<String> linkUrls)
    {
        if (result.hasErrors()) {
            return "Проверьте правильность заполнения полей.";
        }
        if (film.getTitle() == null || film.getTitle().isBlank()) {
            return "Укажите название фильма.";
        }
        if (film.getReleaseYear() != null && film.getReleaseYear() <= 0) {
            return "Год выхода должен быть положительным.";
        }
        try {
            parseDiskNumbers(diskNumbers);
        } catch (IllegalArgumentException e) {
            return "Номера дисков должны быть положительными числами, разделёнными запятой.";
        }

        int linkCount = Math.max(linkUrls == null ? 0 : linkUrls.size(),
                linkTitles == null ? 0 : linkTitles.size());
        for (int i = 0; i < linkCount; i++) {
            String url = (linkUrls != null && i < linkUrls.size()) ? linkUrls.get(i) : null;
            String title = (linkTitles != null && i < linkTitles.size()) ? linkTitles.get(i) : null;
            if ((url == null || url.isBlank()) && title != null && !title.isBlank()) {
                return "Укажите ссылку для заполненной подписи.";
            }
        }
        return null;
    }

    private Film findFilm(Integer id)
    {
        return filmRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Film #" + id + " not found"));
    }

    private void saveDisks(Film film, List<Integer> diskNumbers)
    {
        if (diskNumbers == null) {
            return;
        }

        diskNumbers.stream()
                .filter(number -> number != null && number > 0)
                .distinct()
                .forEach(number -> filmDiskRepository.save(new FilmDisk(film, number)));
    }

    private void saveLinks(Film film, List<String> linkUrls, List<String> linkTitles)
    {
        if (linkUrls == null) {
            return;
        }

        for (int i = 0; i < linkUrls.size(); i++) {
            String url = linkUrls.get(i);
            if (url == null || url.isBlank()) {
                continue;
            }
            String title = (linkTitles != null && i < linkTitles.size()) ? linkTitles.get(i) : null;
            filmLinkRepository.save(new FilmLink(film, url.trim(), title == null || title.isBlank() ? null : title.trim()));
        }
    }

    private List<Integer> parseDiskNumbers(String raw)
    {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }

        List<Integer> numbers = new ArrayList<>();
        for (String part : raw.split(",")) {
            String token = part.trim();
            if (token.isEmpty()) {
                continue;
            }
            try {
                int number = Integer.parseInt(token);
                if (number <= 0) {
                    throw new IllegalArgumentException();
                }
                if (!numbers.contains(number)) {
                    numbers.add(number);
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException();
            }
        }
        return numbers;
    }

    private String formatDiskNumbers(Film film)
    {
        return filmDiskRepository.findByFilm(film).stream()
                .map(FilmDisk::getNumber)
                .sorted()
                .map(String::valueOf)
                .collect(Collectors.joining(", "));
    }

    private Optional<DiskRent> activeRent(Film film)
    {
        List<Integer> numbers = filmDiskRepository.findByFilm(film).stream()
                .map(FilmDisk::getNumber)
                .toList();
        return numbers.isEmpty() ? Optional.empty() : diskRentRepository.findFirstByDiskNumberIn(numbers);
    }
}
