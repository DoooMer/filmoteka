package local.filmoteka;

import local.filmoteka.dao.Film;
import local.filmoteka.dao.FilmDisk;
import local.filmoteka.dao.FilmLink;
import local.filmoteka.dao.Playlist;
import local.filmoteka.dao.PlaylistFilm;
import local.filmoteka.repositories.FilmDiskRepository;
import local.filmoteka.repositories.FilmLinkRepository;
import local.filmoteka.repositories.FilmRepository;
import local.filmoteka.repositories.PlaylistFilmRepository;
import local.filmoteka.repositories.PlaylistRepository;
import local.filmoteka.web.Breadcrumb;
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
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;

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
    private PlaylistRepository playlistRepository;

    @Autowired
    private PlaylistFilmRepository playlistFilmRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MockMvc mockMvc;

    @AfterEach
    void cleanup()
    {
        playlistFilmRepository.deleteAll();
        playlistRepository.deleteAll();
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

    @Test
    @SuppressWarnings("unchecked")
    void playlistsScreenShowsActivePlaylistsWithFilmCounts() throws Exception
    {
        Playlist alpha = playlist("альфа");
        Playlist newYear = playlist("Новый год");
        Playlist deleted = playlist("Удалённый список");
        deleted.setDeletedAt(LocalDateTime.now());
        playlistRepository.saveAll(List.of(alpha, newYear, deleted));

        Film first = filmRepository.save(film("Первый фильм списка"));
        Film second = filmRepository.save(film("Второй фильм списка"));
        Film deletedFilm = film("Удалённый фильм списка");
        deletedFilm.setDeletedAt(LocalDateTime.now());
        deletedFilm = filmRepository.save(deletedFilm);

        playlistFilmRepository.saveAll(List.of(
                playlistFilm(newYear, first),
                playlistFilm(newYear, second),
                playlistFilm(newYear, deletedFilm)
        ));

        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"/playlist\"")))
                .andExpect(content().string(containsString("data-tooltip=\"Списки\"")));

        for (String alias : List.of("/lists", "/playlists")) {
            mockMvc.perform(get(alias))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/playlist"));
        }

        mockMvc.perform(get("/playlist"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("activeMenu", "lists"))
                .andExpect(model().attribute("openAddModal", false))
                .andExpect(model().attribute("error", (Object) null))
                .andExpect(content().string(containsString("Новый год")))
                .andExpect(content().string(containsString("Фильмов: 2")))
                .andExpect(content().string(containsString("Фильмов: 0")))
                .andExpect(content().string(not(containsString("Удалённый список"))))
                .andExpect(content().string(containsString("href=\"/playlist/" + newYear.getId() + "\"")))
                .andExpect(content().string(containsString("id=\"playlist-add-open\"")))
                .andExpect(content().string(containsString("id=\"playlist-add-modal\"")))
                .andExpect(content().string(containsString("name=\"title\"")))
                .andExpect(content().string(containsString("Отмена")));

        String listHtml = mockMvc.perform(get("/playlist"))
                .andReturn().getResponse().getContentAsString();
        assertTrue(listHtml.indexOf("class=\"playlist-cards\"") < listHtml.indexOf("id=\"playlist-add-open\""));
        assertTrue(listHtml.indexOf("id=\"playlist-add-open\"") < listHtml.indexOf("data-playlist-id="));

        List<Playlist> shown = (List<Playlist>) mockMvc.perform(get("/playlist"))
                .andReturn().getModelAndView().getModel().get("playlists");
        assertEquals(List.of(alpha.getId(), newYear.getId()), shown.stream().map(Playlist::getId).toList());
    }

    @Test
    void playlistIsCreatedAndShownOnListsPage() throws Exception
    {
        mockMvc.perform(post("/playlist").param("title", "  На новый год  "))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/playlist"));

        mockMvc.perform(post("/playlist/create").param("title", "Для пятницы"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/playlist"));

        mockMvc.perform(post("/lists").param("title", "Через старый адрес"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/playlist"));

        List<Playlist> saved = playlistRepository.findAllActiveOrderByTitle();
        assertEquals(3, saved.size());
        assertEquals("Для пятницы", saved.get(0).getTitle());
        assertEquals("На новый год", saved.get(1).getTitle());
        assertNotNull(saved.get(0).getCreatedAt());
        assertNotNull(saved.get(0).getUpdatedAt());

        mockMvc.perform(get("/playlist"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Для пятницы")))
                .andExpect(content().string(containsString("На новый год")))
                .andExpect(content().string(containsString("Фильмов: 0")))
                .andExpect(content().string(not(containsString("Списков пока нет"))));
    }

    @Test
    void playlistCreateValidatesTitleAndKeepsModalOpen() throws Exception
    {
        for (String invalidTitle : List.of("", "   ", "я".repeat(256))) {
            mockMvc.perform(post("/playlist").param("title", invalidTitle))
                    .andExpect(status().isOk())
                    .andExpect(model().attribute("openAddModal", true))
                    .andExpect(model().attribute("error", containsStringIgnoringCase("название")))
                    .andExpect(content().string(containsString("data-open-on-load=\"true\"")))
                    .andExpect(content().string(containsString("role=\"alert\"")));
        }

        mockMvc.perform(post("/playlist"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("openAddModal", true));

        mockMvc.perform(get("/playlist"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Списков пока нет")))
                .andExpect(content().string(containsString("class=\"playlist-card playlist-card-add\"")))
                .andExpect(content().string(containsString("id=\"playlist-add-open\"")));

        assertEquals(0, playlistRepository.count());
    }

    @Test
    @SuppressWarnings("unchecked")
    void playlistViewShowsActiveFilmsCrossesAndMenu() throws Exception
    {
        Playlist playlist = playlistRepository.save(playlist("Зимние вечера"));
        Playlist otherPlaylist = playlistRepository.save(playlist("Другой список"));

        Film first = film("а Большой");
        first.setTitleOrigin("Big A");
        first.setReleaseYear(2020);
        first.setDirector("Режиссёр");
        first = filmRepository.save(first);
        filmDiskRepository.save(new FilmDisk(first, 7));

        Film second = filmRepository.save(film("Б Малый"));
        Film sharedOnlyOther = filmRepository.save(film("Только в другом списке"));
        Film deletedFilm = film("Удалённый из каталога");
        deletedFilm.setDeletedAt(LocalDateTime.now());
        deletedFilm = filmRepository.save(deletedFilm);

        playlistFilmRepository.saveAll(List.of(
                playlistFilm(playlist, second),
                playlistFilm(playlist, first),
                playlistFilm(playlist, first),
                playlistFilm(playlist, deletedFilm),
                playlistFilm(otherPlaylist, sharedOnlyOther)
        ));

        mockMvc.perform(get("/playlist/" + playlist.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("playlist/view"))
                .andExpect(model().attribute("activeMenu", "lists"))
                .andExpect(model().attribute("total", 2))
                .andExpect(model().attribute("openEditModal", false))
                .andExpect(model().attribute("editError", (Object) null))
                .andExpect(content().string(containsString("id=\"playlist-detail-title\">Зимние вечера</h4>")))
                .andExpect(content().string(containsString("id=\"playlist-menu-trigger\"")))
                .andExpect(content().string(containsString("data-target=\"playlist-actions-dropdown\"")))
                .andExpect(content().string(containsString("Изменить")))
                .andExpect(content().string(containsString("Удалить")))
                .andExpect(content().string(containsString("Фильмов: 2")))
                .andExpect(content().string(containsString("data-card-href=\"/film/" + first.getId() + "\"")))
                .andExpect(content().string(containsString("action=\"/playlist/" + playlist.getId()
                        + "/films/" + first.getId() + "/remove\"")))
                .andExpect(content().string(containsString("action=\"/playlist/" + playlist.getId()
                        + "/films/" + second.getId() + "/remove\"")))
                .andExpect(content().string(containsString("Убрать фильм «Б Малый» из списка «Зимние вечера»?")))
                .andExpect(content().string(containsString("class=\"disk-chip\"")))
                .andExpect(content().string(containsString(">7</a>")))
                .andExpect(content().string(not(containsString("Удалённый из каталога"))))
                .andExpect(content().string(not(containsString("Только в другом списке"))))
                .andExpect(content().string(not(containsString("В списке пока нет фильмов"))));

        List<Film> films = (List<Film>) mockMvc.perform(get("/playlist/" + playlist.getId()))
                .andReturn().getModelAndView().getModel().get("films");
        assertEquals(List.of(first.getId(), second.getId()), films.stream().map(Film::getId).toList());

        List<Breadcrumb> breadcrumbs = (List<Breadcrumb>) mockMvc.perform(get("/playlist/" + playlist.getId()))
                .andReturn().getModelAndView().getModel().get("breadcrumbs");
        assertEquals(2, breadcrumbs.size());
        assertEquals("Списки", breadcrumbs.get(0).title());
        assertEquals("/playlist", breadcrumbs.get(0).url());
        assertEquals("Зимние вечера", breadcrumbs.get(1).title());

        String html = mockMvc.perform(get("/playlist/" + playlist.getId()))
                .andReturn().getResponse().getContentAsString();
        int titleIndex = html.indexOf("id=\"playlist-detail-title\"");
        int menuIndex = html.indexOf("id=\"playlist-menu-trigger\"");
        int deleteFormIndex = html.indexOf("id=\"playlist-delete-form\"");
        int countIndex = html.indexOf("Фильмов: 2");
        int cardsIndex = html.indexOf("class=\"film-cards playlist-film-cards\"");
        assertTrue(titleIndex >= 0);
        assertTrue(titleIndex < menuIndex);
        assertTrue(menuIndex < deleteFormIndex);
        assertTrue(deleteFormIndex < countIndex);
        assertTrue(countIndex < cardsIndex);

        mockMvc.perform(get("/lists/" + playlist.getId()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/playlist/" + playlist.getId()));

        Playlist emptyPlaylist = playlistRepository.save(playlist("Пустой список"));
        mockMvc.perform(get("/playlist/" + emptyPlaylist.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("В списке пока нет фильмов")))
                .andExpect(content().string(containsString("Фильмов: 0")));

        mockMvc.perform(get("/playlist/" + otherPlaylist.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Только в другом списке")))
                .andExpect(content().string(containsString("Фильмов: 1")));
    }

    @Test
    void playlistFilmIsRemovedOnlyFromSelectedPlaylist() throws Exception
    {
        Playlist firstPlaylist = playlistRepository.save(playlist("Первый список"));
        Playlist secondPlaylist = playlistRepository.save(playlist("Второй список"));
        Film sharedFilm = filmRepository.save(film("Общий фильм"));
        playlistFilmRepository.save(playlistFilm(firstPlaylist, sharedFilm));
        playlistFilmRepository.save(playlistFilm(secondPlaylist, sharedFilm));

        mockMvc.perform(post("/playlist/" + firstPlaylist.getId() + "/films/" + sharedFilm.getId() + "/remove"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/playlist/" + firstPlaylist.getId()));

        assertEquals(0, playlistFilmRepository.findByPlaylist(firstPlaylist).size());
        assertEquals(1, playlistFilmRepository.findByPlaylist(secondPlaylist).size());
        assertEquals(1, filmRepository.findAllById(List.of(sharedFilm.getId())).size());

        mockMvc.perform(post("/playlist/" + firstPlaylist.getId() + "/films/" + sharedFilm.getId() + "/remove"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/playlist/" + firstPlaylist.getId()));
        assertEquals(1, playlistFilmRepository.findByPlaylist(secondPlaylist).size());

        mockMvc.perform(get("/playlist/" + secondPlaylist.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Общий фильм")))
                .andExpect(content().string(containsString("Фильмов: 1")));
    }

    @Test
    void playlistTitleCanBeUpdatedWithValidation() throws Exception
    {
        Playlist playlist = playlistRepository.save(playlist("Старое название"));

        mockMvc.perform(post("/playlist/" + playlist.getId() + "/update").param("title", "  Новое название  "))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/playlist/" + playlist.getId()));

        assertEquals("Новое название", playlistRepository.findById(playlist.getId()).orElseThrow().getTitle());
        mockMvc.perform(get("/playlist/" + playlist.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"playlist-detail-title\">Новое название</h4>")))
                .andExpect(content().string(containsString("data-initial-title=\"Новое название\"")));

        for (String invalidTitle : List.of("", "   ", "я".repeat(256))) {
            mockMvc.perform(post("/playlist/" + playlist.getId() + "/update").param("title", invalidTitle))
                    .andExpect(status().isOk())
                    .andExpect(view().name("playlist/view"))
                    .andExpect(model().attribute("openEditModal", true))
                    .andExpect(model().attribute("editError", containsStringIgnoringCase("название")))
                    .andExpect(model().attribute("playlist", org.hamcrest.Matchers.hasProperty("title",
                            org.hamcrest.Matchers.is("Новое название"))))
                    .andExpect(content().string(containsString("data-open-on-load=\"true\"")))
                    .andExpect(content().string(containsString("id=\"playlist-edit-modal\"")))
                    .andExpect(content().string(containsString("role=\"alert\"")));
        }

        mockMvc.perform(post("/playlist/" + playlist.getId() + "/update"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("openEditModal", true));

        assertEquals("Новое название", playlistRepository.findById(playlist.getId()).orElseThrow().getTitle());
    }

    @Test
    void playlistIsSoftDeletedWithConfirmationForm() throws Exception
    {
        Playlist first = playlistRepository.save(playlist("На удаление"));
        Playlist second = playlistRepository.save(playlist("Останется"));
        Film film = filmRepository.save(film("Фильм после удаления списка"));
        playlistFilmRepository.save(playlistFilm(first, film));
        playlistFilmRepository.save(playlistFilm(second, film));

        mockMvc.perform(get("/playlist/" + first.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("action=\"/playlist/" + first.getId() + "/delete\"")))
                .andExpect(content().string(containsString("id=\"playlist-delete-action\"")))
                .andExpect(content().string(containsString("form=\"playlist-delete-form\"")))
                .andExpect(content().string(containsString("Удалить список «На удаление»? Фильмы останутся в каталоге.")));

        mockMvc.perform(get("/playlist/" + first.getId() + "/delete"))
                .andExpect(status().isMethodNotAllowed());

        mockMvc.perform(post("/playlist/" + first.getId() + "/delete"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/playlist"));

        Playlist deleted = playlistRepository.findById(first.getId()).orElseThrow();
        assertNotNull(deleted.getDeletedAt());
        assertEquals(2, playlistRepository.count());
        assertEquals(List.of(second.getId()), playlistRepository.findAllActiveOrderByTitle().stream()
                .map(Playlist::getId).toList());
        assertEquals(1, playlistFilmRepository.findByPlaylist(second).size());
        assertEquals(1, filmRepository.findAllById(List.of(film.getId())).size());

        mockMvc.perform(get("/playlist/" + first.getId())).andExpect(status().isNotFound());
        mockMvc.perform(post("/playlist/" + first.getId() + "/update").param("title", "Восстановленный"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/playlist/" + first.getId() + "/delete"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/playlist/" + first.getId() + "/films/" + film.getId() + "/remove"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/playlist"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Останется")))
                .andExpect(content().string(not(containsString("На удаление"))));

        mockMvc.perform(get("/playlist/999999")).andExpect(status().isNotFound());
        mockMvc.perform(post("/playlist/999999/update").param("title", "Нет")).andExpect(status().isNotFound());
    }

    @Test
    void filmViewCanAddFilmToPlaylistAndShowToast() throws Exception
    {
        Film film = filmRepository.save(film("Интерстеллар"));
        Playlist one = playlistRepository.save(playlist("Архив"));
        Playlist two = playlistRepository.save(playlist("Любимое"));

        mockMvc.perform(get("/film/" + film.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"film-add-to-list-open\"")))
                .andExpect(content().string(containsString("Добавить в список")))
                .andExpect(content().string(containsString("id=\"film-add-to-list-modal\"")))
                .andExpect(content().string(containsString("Архив")))
                .andExpect(content().string(containsString("Любимое")))
                .andExpect(content().string(containsString("action=\"/playlist/" + one.getId() + "/films/" + film.getId() + "/add\"")));

        mockMvc.perform(post("/playlist/" + two.getId() + "/films/" + film.getId() + "/add"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/film/" + film.getId()))
                .andExpect(flash().attribute("toast", "Добавлен в список Любимое"));

        mockMvc.perform(post("/playlist/" + two.getId() + "/films/" + film.getId() + "/add"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/film/" + film.getId()));

        List<PlaylistFilm> links = playlistFilmRepository.findByPlaylist(two);
        assertEquals(1, links.size());
        assertEquals(film.getId(), links.get(0).getFilm().getId());

        mockMvc.perform(get("/film/" + film.getId()).flashAttr("toast", "Добавлен в список Любимое"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("data-toast=\"Добавлен в список Любимое\"")));

        mockMvc.perform(post("/playlist/999999/films/" + film.getId() + "/add"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/playlist/" + one.getId() + "/films/999999/add"))
                .andExpect(status().isNotFound());
    }

    private Playlist playlist(String title)
    {
        Playlist playlist = new Playlist();
        playlist.setTitle(title);
        return playlist;
    }

    private PlaylistFilm playlistFilm(Playlist playlist, Film film)
    {
        PlaylistFilm playlistFilm = new PlaylistFilm();
        playlistFilm.setPlaylist(playlist);
        playlistFilm.setFilm(film);
        return playlistFilm;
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
