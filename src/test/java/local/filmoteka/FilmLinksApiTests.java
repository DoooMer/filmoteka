package local.filmoteka;

import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmLink;
import local.filmoteka.repositories.FilmLinkRepository;
import local.filmoteka.repositories.FilmRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FilmLinksApiTests
{
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private FilmRepository filmRepository;

    @Autowired
    private FilmLinkRepository linkRepository;

    @AfterEach
    void cleanup()
    {
        linkRepository.deleteAll();
        filmRepository.deleteAll();
    }

    @Test
    void viewPageShowsEditLinksButtonAndModalEvenWithoutLinks() throws Exception
    {
        Film film = newFilm("Без ссылок");

        mockMvc.perform(get("/film/" + film.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"edit-film-links\"")))
                .andExpect(content().string(containsString("Изменить ссылки")))
                .andExpect(content().string(containsString("id=\"film-links-modal\"")))
                .andExpect(content().string(containsString("id=\"film-links-form\"")))
                .andExpect(content().string(containsString("Сохранить")))
                .andExpect(content().string(containsString("Отмена")))
                .andExpect(content().string(not(containsString("links/add"))))
                .andExpect(content().string(containsString("data-target=\"film-actions-dropdown\"")))
                .andExpect(content().string(containsString("data-confirm=\"Удалить фильм «Без ссылок»?\"")))
                .andExpect(content().string(containsString("/film/" + film.getId() + "/rent")))
                .andExpect(content().string(containsString("/film/" + film.getId() + "/edit")))
                .andExpect(content().string(containsString("/film/" + film.getId() + "/delete")))
                .andExpect(content().string(not(containsString("film-detail-footer"))));
    }

    @Test
    void listJsonReturnsCurrentLinks() throws Exception
    {
        Film film = newFilm("Со ссылками");
        FilmLink first = linkRepository.save(new FilmLink(film, "https://one.example", "Один"));
        linkRepository.save(new FilmLink(film, "https://two.example", null));

        mockMvc.perform(get("/film/" + film.getId() + "/links")
                        .accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(first.getId()))
                .andExpect(jsonPath("$[0].title").value("Один"))
                .andExpect(jsonPath("$[0].link").value("https://one.example"))
                .andExpect(jsonPath("$[1].link").value("https://two.example"));
    }

    @Test
    void updateJsonAddsEditsAndDeletesLinks() throws Exception
    {
        Film film = newFilm("Редактирование");
        FilmLink keep = linkRepository.save(new FilmLink(film, "https://old.example", "Старая"));
        FilmLink remove = linkRepository.save(new FilmLink(film, "https://remove.example", "Удалить"));

        String body = """
                [
                  {"id": %d, "title": "  Новая подпись  ", "link": "  https://updated.example  "},
                  {"title": "", "link": "https://added.example"},
                  {"title": "   ", "link": "   "}
                ]
                """.formatted(keep.getId());

        mockMvc.perform(put("/film/" + film.getId() + "/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].id").value(keep.getId()))
                .andExpect(jsonPath("$[0].title").value("Новая подпись"))
                .andExpect(jsonPath("$[0].link").value("https://updated.example"))
                .andExpect(jsonPath("$[1].link").value("https://added.example"))
                .andExpect(jsonPath("$[1].title").doesNotExist());

        Film freshFilm = filmRepository.findById(film.getId()).orElseThrow();
        List<FilmLink> stored = linkRepository.findByFilmOrderByIdAsc(freshFilm);
        assertEquals(2, stored.size());
        assertTrue(linkRepository.findById(remove.getId()).isEmpty());
        assertEquals("Новая подпись", linkRepository.findById(keep.getId()).orElseThrow().getTitle());
        assertNull(stored.get(1).getTitle());

        mockMvc.perform(get("/film/" + film.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("https://updated.example")))
                .andExpect(content().string(containsString("https://added.example")))
                .andExpect(content().string(not(containsString("https://remove.example"))));
    }

    @Test
    void updateJsonRejectsInvalidRowsWithoutPartialChanges() throws Exception
    {
        Film film = newFilm("Валидация");
        FilmLink existing = linkRepository.save(new FilmLink(film, "https://keep.example", "Оставить"));

        mockMvc.perform(put("/film/" + film.getId() + "/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"id\": " + existing.getId() + ", \"title\": \"\", \"link\": \"\"},"
                                + "{\"title\": \"Только подпись\", \"link\": \"  \"}]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        FilmLink after = linkRepository.findById(existing.getId()).orElseThrow();
        assertEquals("https://keep.example", after.getLink());
        assertEquals("Оставить", after.getTitle());
        assertEquals(1, linkRepository.findByFilmOrderByIdAsc(film).size());
    }

    @Test
    void updateJsonRejectsLinksOfAnotherFilm() throws Exception
    {
        Film first = newFilm("Первый");
        Film second = newFilm("Второй");
        FilmLink foreign = linkRepository.save(new FilmLink(second, "https://foreign.example", "Чужая"));

        mockMvc.perform(put("/film/" + first.getId() + "/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[{\"id\": " + foreign.getId() + ", \"title\": \"Перехват\","
                                + " \"link\": \"https://stolen.example\"}]"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").exists());

        Film freshFirst = filmRepository.findById(first.getId()).orElseThrow();
        assertFalse(linkRepository.findByFilmOrderByIdAsc(freshFirst).iterator().hasNext());
        FilmLink unchanged = linkRepository.findById(foreign.getId()).orElseThrow();
        assertEquals("https://foreign.example", unchanged.getLink());
        assertEquals("Чужая", unchanged.getTitle());
    }

    private Film newFilm(String title)
    {
        Film film = new Film();
        film.setTitle(title);
        film.setReleaseYear(2023);
        return filmRepository.save(film);
    }
}
