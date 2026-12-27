package local.filmoteka.controllers;

import local.filmoteka.repositories.FilmDiskRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ListsController {

    private final FilmDiskRepository filmDiskRepository;

    public ListsController(FilmDiskRepository filmDiskRepository) {
        this.filmDiskRepository = filmDiskRepository;
    }

    @GetMapping("/lists")
    public String lists(Model model) {
        model.addAttribute("disks", filmDiskRepository.findDiskSummaries());
        return "lists/list";
    }
}
