package local.filmoteka.controllers;

import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmLink;
import local.filmoteka.repositories.FilmLinkRepository;
import local.filmoteka.repositories.FilmRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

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
}
