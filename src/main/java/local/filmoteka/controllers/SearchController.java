package local.filmoteka.controllers;

import local.filmoteka.dao.Film;
import local.filmoteka.repositories.FilmRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Controller
public class SearchController {

    private final FilmRepository filmRepository;

    public SearchController(FilmRepository filmRepository) {
        this.filmRepository = filmRepository;
    }

    @GetMapping("/search")
    public String search(@RequestParam Optional<String> search, @RequestParam Optional<Integer> page, Model model) {
        final String query = search.orElse("");
        final int currentPage = page.orElse(1);
        PageRequest pagination = PageRequest.of(currentPage - 1, 20, Sort.by("title").ascending());

        Page<Film> filmsList;
        if (!query.isEmpty()) {
            filmsList = filmRepository.findAllBySearch("%" + query + "%", pagination);
        } else {
            filmsList = filmRepository.findAll(pagination);
        }

        List<Integer> pages = new ArrayList<>(filmsList.getTotalPages());
        for (int i = 1; i <= filmsList.getTotalPages(); i++) {
            pages.add(i);
        }
        if (!pages.isEmpty()) {
            pages = pages.subList(Math.max(currentPage - 3, 0), Math.min(currentPage + 2, pages.size()));
        }

        model.addAttribute("films", filmsList.getContent());
        model.addAttribute("pages", pages);
        model.addAttribute("maxPages", pages.isEmpty() ? 0 : Collections.max(pages));
        model.addAttribute("currentPage", currentPage);
        model.addAttribute("total", filmsList.getTotalElements());
        model.addAttribute("search", query);

        return "search/list";
    }
}
