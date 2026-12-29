package local.filmoteka.controllers;

import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmLink;
import local.filmoteka.repositories.FilmLinkRepository;
import local.filmoteka.repositories.FilmRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Controller
public class LinkController
{
    private final FilmRepository filmRepository;

    private final FilmLinkRepository linkRepository;

    public LinkController(FilmRepository filmRepository, FilmLinkRepository linkRepository)
    {
        this.filmRepository = filmRepository;
        this.linkRepository = linkRepository;
    }

    @GetMapping("/film/{film_id}/links/add")
    public String add(@PathVariable("film_id") Integer id, Model model)
    {
        Film film = filmRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Film #" + id + " not found"));

        model.addAttribute("film", film);
        model.addAttribute("link", new FilmLink());

        return "link/add";
    }

    @PostMapping("/film/{film_id}/links/create")
    public String create(@PathVariable("film_id") Integer id, @ModelAttribute FilmLink link, BindingResult result)
    {
        Film film = filmRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Film #" + id + " not found"));

        if (result.hasErrors()) {
            return "link/add";
        }

        link.setFilm(film);

        linkRepository.save(link);

        return "redirect:/film/" + id;
    }

    @GetMapping("/links/{id}/edit")
    public String edit(@PathVariable Integer id, Model model)
    {
        FilmLink link = linkRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Link #" + id + " not found"));
        model.addAttribute("link", link);

        return "link/edit";
    }

    @PostMapping("/links/{id}/update")
    public String update(@PathVariable Integer id, @ModelAttribute FilmLink link, BindingResult result)
    {
        if (result.hasErrors()) {
            link.setId(id);
            return "link/edit";
        }

        FilmLink existing = linkRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Link #" + id + " not found"));
        existing.setTitle(link.getTitle());
        existing.setLink(link.getLink());
        linkRepository.save(existing);

        return "redirect:/film/" + existing.getFilm().getId();
    }

    @GetMapping(value = "/film/{film_id}/links", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public List<FilmLinkPayload> listJson(@PathVariable("film_id") Integer id)
    {
        Film film = findFilm(id);
        return linkRepository.findByFilmOrderByIdAsc(film).stream()
                .map(this::toPayload)
                .toList();
    }

    @Transactional
    @PutMapping(value = "/film/{film_id}/links", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> updateJson(@PathVariable("film_id") Integer id,
                                        @RequestBody(required = false) List<FilmLinkPayload> payload)
    {
        Film film = findFilm(id);
        List<FilmLink> existing = linkRepository.findByFilmOrderByIdAsc(film);
        Map<Integer, FilmLink> existingById = new HashMap<>();
        for (FilmLink link : existing) {
            existingById.put(link.getId(), link);
        }

        List<FilmLinkPayload> normalized = new ArrayList<>();
        Set<Integer> keptIds = new HashSet<>();
        for (FilmLinkPayload item : payload == null ? List.<FilmLinkPayload>of() : payload) {
            if (item == null) {
                continue;
            }
            String url = item.link() == null ? "" : item.link().trim();
            String title = item.title() == null ? "" : item.title().trim();
            if (url.isEmpty()) {
                if (!title.isEmpty()) {
                    return badRequest("Укажите ссылку для заполненной подписи.");
                }
                continue;
            }
            if (item.id() != null) {
                if (!existingById.containsKey(item.id())) {
                    return badRequest("Ссылка #" + item.id() + " не принадлежит этому фильму.");
                }
                if (!keptIds.add(item.id())) {
                    continue;
                }
            }
            normalized.add(new FilmLinkPayload(item.id(), title.isEmpty() ? null : title, url));
        }

        List<FilmLink> removed = existing.stream()
                .filter(link -> !keptIds.contains(link.getId()))
                .toList();
        linkRepository.deleteAll(removed);

        for (FilmLinkPayload item : normalized) {
            if (item.id() == null) {
                linkRepository.save(new FilmLink(film, item.link(), item.title()));
            } else {
                FilmLink link = existingById.get(item.id());
                link.setLink(item.link());
                link.setTitle(item.title());
                linkRepository.save(link);
            }
        }

        List<FilmLink> savedLinks = linkRepository.findByFilmOrderByIdAsc(film);
        film.getLinks().clear();
        film.getLinks().addAll(savedLinks);

        return ResponseEntity.ok(savedLinks.stream().map(this::toPayload).toList());
    }

    private Film findFilm(Integer id)
    {
        return filmRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Film #" + id + " not found"));
    }

    private FilmLinkPayload toPayload(FilmLink link)
    {
        return new FilmLinkPayload(link.getId(), link.getTitle(), link.getLink());
    }

    private ResponseEntity<Map<String, String>> badRequest(String message)
    {
        return ResponseEntity.badRequest().body(Map.of("message", message));
    }

    public record FilmLinkPayload(Integer id, String title, String link)
    {
    }
}
