package local.filmoteka.controllers;

import com.opencsv.CSVReader;
import com.opencsv.exceptions.CsvValidationException;
import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmDisk;
import local.filmoteka.repositories.FilmDiskRepository;
import local.filmoteka.repositories.FilmRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

@RequestMapping("/_import")
@Controller
public class ImportController
{
    private final FilmRepository filmRepository;

    private final FilmDiskRepository filmDiskRepository;

    public ImportController(FilmRepository filmRepository, FilmDiskRepository filmDiskRepository)
    {
        this.filmRepository = filmRepository;
        this.filmDiskRepository = filmDiskRepository;
    }

    @GetMapping
    public String start(Model model)
    {
        return "import/start";
    }

    @PostMapping("/load")
    public String load(@RequestParam MultipartFile file, Model model)
    {
        int imported = 0;

        try (CSVReader reader = new CSVReader(new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8))) {
            reader.readNext();
            String[] line;
            while ((line = reader.readNext()) != null) {
                if (line.length < 7) {
                    continue;
                }
                Film film = new Film();
                film.setTitle(line[2]);
                film.setReleaseYear(parseInt(line[3]));
                film.setGenre(line[4]);
                film.setDirector(line[5]);
                film.setActors(line[6]);

                film = filmRepository.save(film);

                Integer diskNumber = parseInt(line[1]);
                if (diskNumber != null && diskNumber > 0) {
                    filmDiskRepository.save(new FilmDisk(film, diskNumber));
                }
                imported++;
            }
        } catch (IOException | CsvValidationException e) {
            e.printStackTrace();
        }

        model.addAttribute("imported", imported);

        return "import/success";
    }

    private Integer parseInt(String value)
    {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
