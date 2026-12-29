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
    void searchEndpointsUseSameSearchAndTrimQueries() throws Exception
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

        mockMvc.perform(get("/").param("search", "РЕГИСТРПОИСК"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 1L))
                .andExpect(content().string(containsString("РегистрПоиск Фильм")))
                .andExpect(content().string(not(containsString("ЧужойУникальныйФильм"))));

        mockMvc.perform(get("/search").param("search", " 642 "))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 1L))
                .andExpect(content().string(containsString("РегистрПоиск Фильм")));

        mockMvc.perform(get("/").param("search", "642"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 1L))
                .andExpect(content().string(containsString("РегистрПоиск Фильм")));

        mockMvc.perform(get("/").param("search", "642abc"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 0L))
                .andExpect(content().string(not(containsString("РегистрПоиск Фильм"))));

        mockMvc.perform(get("/search").param("search", "   "))
                .andExpect(status().isOk())
                .andExpect(model().attribute("total", 0L))
                .andExpect(model().attribute("search", ""))
                .andExpect(content().string(not(containsString("Найдено:"))));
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
