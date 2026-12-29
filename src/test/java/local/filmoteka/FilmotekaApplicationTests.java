package local.filmoteka;

import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmDisk;
import local.filmoteka.dao.FilmLink;
import local.filmoteka.repositories.FilmDiskRepository;
import local.filmoteka.repositories.FilmLinkRepository;
import local.filmoteka.repositories.FilmRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class FilmotekaApplicationTests
{
    @Autowired
    private FilmRepository filmRepository;

    @Autowired
    private FilmDiskRepository filmDiskRepository;

    @Autowired
    private FilmLinkRepository filmLinkRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @AfterEach
    void cleanup()
    {
        filmLinkRepository.deleteAll();
        filmDiskRepository.deleteAll();
        filmRepository.deleteAll();
    }

    @Test
    void contextLoads()
    {
    }

    @Test
    void searchIsCaseInsensitiveAcrossAllNonServiceFilmFields()
    {
        Film byTitle = film("Космическая Одиссея");
        Film byOrigin = film("Обычный фильм А");
        byOrigin.setTitleOrigin("Quantum Harbor");
        Film byYear = film("Обычный фильм Б");
        byYear.setReleaseYear(1876);
        Film byGenre = film("Обычный фильм В");
        byGenre.setGenre("РетроспективныйЖанр");
        Film byDirector = film("Обычный фильм Г");
        byDirector.setDirector("Андрей Тарковский");
        Film byActors = film("Обычный фильм Д");
        byActors.setActors("Первый актёр, " + "ДлинныйСписокАктёров".repeat(100) + ", Сигурни Уивер");
        Film byCover = film("Обычный фильм Е");
        byCover.setCoverImageUrl("https://cdn.example/Covers/PosterMarkerAbC.jpg");

        filmRepository.saveAll(List.of(byTitle, byOrigin, byYear, byGenre, byDirector, byActors, byCover));

        assertSearchReturns("космическая одиссея", byTitle);
        assertSearchReturns("QUANTUM HARBOR", byOrigin);
        assertSearchReturns("1876", byYear);
        assertSearchReturns("ретроспективныйжанр", byGenre);
        assertSearchReturns("ТАРКОВСКИЙ", byDirector);
        assertSearchReturns("сигурни уивер", byActors);
        assertSearchReturns("POSTERMARKERABC", byCover);
    }

    @Test
    void searchFindsByExactDiskNumberOnlyWhenQueryIsInteger()
    {
        Film onDisk42 = film("Фильм только про диск");
        onDisk42 = filmRepository.save(onDisk42);
        filmDiskRepository.saveAll(List.of(
                new FilmDisk(onDisk42, 42),
                new FilmDisk(onDisk42, 77)
        ));

        Film onDisk142 = film("Другой фильм только про диск");
        onDisk142 = filmRepository.save(onDisk142);
        filmDiskRepository.save(new FilmDisk(onDisk142, 142));

        assertSearchReturns("42", onDisk42);
        assertSearchReturns(" 42 ", onDisk42);
        assertSearchReturns("142", onDisk142);
        assertSearchReturns("4_2");
        assertSearchReturns("42abc");
        assertSearchReturns("abc42");
        assertSearchReturns("42.0");
        assertSearchReturns("999999999999999999999999999");
    }

    @Test
    void searchDoesNotUseLinksIdsOrAuditTimestamps()
    {
        Film film = film("СобственноеПолеБезЦифр");
        film.setCreatedAt(LocalDateTime.of(1988, 2, 3, 4, 5));
        film = filmRepository.save(film);
        filmLinkRepository.save(new FilmLink(film, "https://link-only-marker.example/path",
                "ПодписьТолькоСсылкиМаркер"));
        jdbcTemplate.update("update films set updated_at = ? where id = ?",
                Timestamp.valueOf(LocalDateTime.of(1989, 6, 7, 8, 9)), film.getId());

        assertSearchReturns("link-only-marker");
        assertSearchReturns("подписьтолькоссылкимаркер");
        assertSearchReturns(film.getId().toString());
        assertSearchReturns("1988-02-03");
        assertSearchReturns("1989-06-07");
    }

    @Test
    void searchReturnsFilmOnceAndIgnoresMatchingLinksOrMultipleDisks()
    {
        Film matching = film("ПовторныйМаркер");
        matching.setDirector("ПовторныйМаркер");
        matching.setGenre("ПовторныйМаркер");
        matching = filmRepository.save(matching);
        filmDiskRepository.saveAll(List.of(
                new FilmDisk(matching, 555771),
                new FilmDisk(matching, 555772)
        ));
        filmLinkRepository.save(new FilmLink(matching, "https://example.test/first", "ПовторныйМаркер"));

        Film relatedOnly = film("Фильм без текстового совпадения");
        relatedOnly = filmRepository.save(relatedOnly);
        filmDiskRepository.save(new FilmDisk(relatedOnly, 555777));
        filmLinkRepository.save(new FilmLink(relatedOnly, "https://repeat-marker.example",
                "ПовторныйМаркер"));

        assertSearchReturns("повторныймаркер", matching);
    }

    @Test
    void softDeletedFilmsAreExcludedFromSearch()
    {
        Film active = filmRepository.save(film("СкрытыйМаркер Активный"));
        Film deleted = film("СкрытыйМаркер Удалённый");
        deleted.setDeletedAt(LocalDateTime.now());
        filmRepository.save(deleted);

        assertSearchReturns("скрытыймаркер", active);
    }

    @Test
    void searchEndpointTrimsQueries() throws Exception
    {
        Film film = film("РегистрПоиск Фильм");
        film.setTitleOrigin("RegistrySearch Original");
        filmRepository.save(film);
        filmDiskRepository.save(new FilmDisk(film, 642));
        filmRepository.save(film("ЧужойУникальныйФильм"));

        mockMvc.perform(get("/search").param("search", "  регистрпоиск  "))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 1L))
                .andExpect(model().attribute("search", "регистрпоиск"))
                .andExpect(content().string(containsString("РегистрПоиск Фильм")))
                .andExpect(content().string(not(containsString("ЧужойУникальныйФильм"))));

        mockMvc.perform(get("/search").param("search", "REGISTRYSEARCH ORIGINAL"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 1L))
                .andExpect(content().string(containsString("РегистрПоиск Фильм")));

        mockMvc.perform(get("/search").param("search", " 642 "))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 1L))
                .andExpect(content().string(containsString("РегистрПоиск Фильм")));

        mockMvc.perform(get("/search").param("search", "   "))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 0L))
                .andExpect(model().attribute("search", ""))
                .andExpect(content().string(not(containsString("Найдено:"))));
    }

    @Test
    void indexFiltersFilmsByDisk() throws Exception
    {
        Film film = filmRepository.save(film("ФильмНужногоДиска"));
        filmDiskRepository.save(new FilmDisk(film, 642));
        Film other = filmRepository.save(film("ФильмДругогоДиска"));
        filmDiskRepository.save(new FilmDisk(other, 1642));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 2L));

        mockMvc.perform(get("/").param("disk", "642"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 1L))
                .andExpect(model().attribute("disk", 642))
                .andExpect(content().string(containsString("ФильмНужногоДиска")))
                .andExpect(content().string(not(containsString("ФильмДругогоДиска"))));

        mockMvc.perform(get("/").param("disk", "643"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 0L))
                .andExpect(content().string(containsString("Фильмы не найдены")));

        mockMvc.perform(get("/").param("disk", "642abc"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void filmListsLinkToNextPageForLazyLoading() throws Exception
    {
        for (int i = 1; i <= 25; i++) {
            Film film = filmRepository.save(film(String.format("LazyFilm %02d", i)));
            filmDiskRepository.save(new FilmDisk(film, 321));
        }

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-film-list-next rel=\"next\" href=\"/?page=2\"")))
                .andExpect(content().string(not(containsString("rel=\"prev\""))))
                .andExpect(content().string(containsString("LazyFilm 20")))
                .andExpect(content().string(not(containsString("LazyFilm 21"))));

        mockMvc.perform(get("/").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-film-list-next"))))
                .andExpect(content().string(containsString("rel=\"prev\" href=\"/?page=1\"")))
                .andExpect(content().string(containsString("LazyFilm 21")))
                .andExpect(content().string(not(containsString("LazyFilm 20"))));

        mockMvc.perform(get("/").param("disk", "321"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("rel=\"next\" href=\"/?page=2&amp;disk=321\"")));

        mockMvc.perform(get("/").param("disk", "321").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-film-list-next"))))
                .andExpect(content().string(containsString("rel=\"prev\" href=\"/?page=1&amp;disk=321\"")));

        mockMvc.perform(get("/search").param("search", "LazyFilm"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("rel=\"next\" href=\"/search?page=2&amp;search=LazyFilm\"")));

        mockMvc.perform(get("/search").param("search", "LazyFilm").param("page", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-film-list-next"))))
                .andExpect(content().string(containsString("LazyFilm 25")));

        mockMvc.perform(get("/search").param("search", "LazyFilm 01"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("data-film-list-next"))));
    }

    @Test
    void filmsWithSameTitleArePagedInStableOrder() throws Exception
    {
        List<Integer> ids = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            ids.add(filmRepository.save(film("Одинаковое название")).getId());
        }

        for (String path : List.of("/", "/search")) {
            List<Integer> shown = new ArrayList<>();
            for (String page : List.of("1", "2")) {
                @SuppressWarnings("unchecked")
                List<Film> films = (List<Film>) mockMvc.perform(get(path).param("search", "Одинаковое").param("page", page))
                        .andExpect(status().isOk())
                        .andReturn().getModelAndView().getModel().get("films");
                films.forEach(film -> shown.add(film.getId()));
            }
            assertEquals(ids, shown);
        }
    }

    private Film film(String title)
    {
        Film film = new Film();
        film.setTitle(title);
        return film;
    }

    private void assertSearchReturns(String query, Film... expected)
    {
        Page<Film> result = filmRepository.findAllBySearch(query, PageRequest.of(0, 50));
        List<Integer> expectedIds = Arrays.stream(expected)
                .map(Film::getId)
                .sorted()
                .toList();
        List<Integer> actualIds = result.getContent().stream()
                .map(Film::getId)
                .sorted()
                .toList();

        assertEquals(expectedIds, actualIds, "Unexpected results for query: " + query);
        assertEquals(expected.length, result.getTotalElements(), "Unexpected total for query: " + query);
    }

}
