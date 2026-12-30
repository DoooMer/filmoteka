package local.filmoteka.controllers;

import local.filmoteka.dao.Film;
import local.filmoteka.dao.Playlist;
import local.filmoteka.dao.PlaylistFilm;
import local.filmoteka.repositories.FilmRepository;
import local.filmoteka.repositories.PlaylistFilmRepository;
import local.filmoteka.repositories.PlaylistRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Controller
public class PlaylistController
{
    private static final int MAX_TITLE_LENGTH = 255;

    private static final String PLAYLISTS_REDIRECT = "redirect:/playlist";

    private final PlaylistRepository playlistRepository;

    private final PlaylistFilmRepository playlistFilmRepository;

    private final FilmRepository filmRepository;

    public PlaylistController(PlaylistRepository playlistRepository, PlaylistFilmRepository playlistFilmRepository,
                              FilmRepository filmRepository)
    {
        this.playlistRepository = playlistRepository;
        this.playlistFilmRepository = playlistFilmRepository;
        this.filmRepository = filmRepository;
    }

    @GetMapping("/playlist")
    public String lists(Model model)
    {
        return showLists(model, new Playlist(), null, false);
    }

    @GetMapping({"/lists", "/playlists"})
    public String listsAlias()
    {
        return PLAYLISTS_REDIRECT;
    }

    @PostMapping({"/playlist", "/playlist/create", "/lists", "/lists/create", "/playlists"})
    public String create(@RequestParam(required = false) String title, Model model)
    {
        String normalizedTitle = title == null ? "" : title.strip();
        String error = titleError(normalizedTitle);

        Playlist playlist = new Playlist();
        playlist.setTitle(normalizedTitle);
        if (error != null) {
            return showLists(model, playlist, error, true);
        }

        playlistRepository.save(playlist);
        return PLAYLISTS_REDIRECT;
    }

    @GetMapping("/playlist/{id}")
    public String view(@PathVariable Integer id, Model model)
    {
        Playlist playlist = findActivePlaylist(id);
        return showPlaylist(model, playlist, playlist.getTitle(), null, false);
    }

    @GetMapping({"/lists/{id}", "/playlists/{id}"})
    public String viewAlias(@PathVariable Integer id)
    {
        return "redirect:/playlist/" + id;
    }

    @Transactional
    @PostMapping({"/playlist/{id}/update", "/lists/{id}/update"})
    public String update(@PathVariable Integer id, @RequestParam(required = false) String title, Model model)
    {
        Playlist playlist = findActivePlaylist(id);
        String normalizedTitle = title == null ? "" : title.strip();
        String error = titleError(normalizedTitle);
        if (error != null) {
            return showPlaylist(model, playlist, normalizedTitle, error, true);
        }

        playlist.setTitle(normalizedTitle);
        playlistRepository.save(playlist);
        return "redirect:/playlist/" + id;
    }

    @PostMapping({"/playlist/{id}/films/{filmId}/remove", "/lists/{id}/films/{filmId}/remove"})
    public String removeFilm(@PathVariable Integer id, @PathVariable Integer filmId)
    {
        findActivePlaylist(id);
        playlistFilmRepository.deleteByPlaylistIdAndFilmId(id, filmId);
        return "redirect:/playlist/" + id;
    }

    @Transactional
    @PostMapping("/playlist/{id}/films/{filmId}/add")
    public String addFilm(@PathVariable Integer id, @PathVariable Integer filmId, RedirectAttributes redirectAttributes)
    {
        Playlist playlist = findActivePlaylist(id);
        Film film = filmRepository.findById(filmId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Фильм не найден"));
        if (!playlistFilmRepository.existsByPlaylistIdAndFilmId(id, filmId)) {
            PlaylistFilm item = new PlaylistFilm();
            item.setPlaylist(playlist);
            item.setFilm(film);
            playlistFilmRepository.save(item);
        }
        redirectAttributes.addFlashAttribute("toast", "Добавлен в список " + playlist.getTitle());
        return "redirect:/film/" + filmId;
    }

    @Transactional
    @PostMapping({"/playlist/{id}/delete", "/lists/{id}/delete"})
    public String delete(@PathVariable Integer id)
    {
        Playlist playlist = findActivePlaylist(id);
        playlist.setDeletedAt(LocalDateTime.now());
        playlistRepository.save(playlist);
        return PLAYLISTS_REDIRECT;
    }

    private String showLists(Model model, Playlist playlist, String error, boolean openAddModal)
    {
        List<Playlist> playlists = playlistRepository.findAllActiveOrderByTitle();
        Map<Integer, Long> filmCounts = new LinkedHashMap<>();
        playlists.forEach(item -> filmCounts.put(item.getId(), 0L));
        if (!playlists.isEmpty()) {
            for (Object[] row : playlistFilmRepository.countFilmsByPlaylists(playlists)) {
                filmCounts.put((Integer) row[0], (Long) row[1]);
            }
        }

        model.addAttribute("playlists", playlists);
        model.addAttribute("filmCounts", filmCounts);
        model.addAttribute("playlist", playlist);
        model.addAttribute("error", error);
        model.addAttribute("openAddModal", openAddModal);
        return "playlist/list";
    }

    private String showPlaylist(Model model, Playlist playlist, String editTitle, String editError, boolean openEditModal)
    {
        List<Film> films = playlistFilmRepository.findActiveItemsByPlaylistId(playlist.getId()).stream()
                .map(PlaylistFilm::getFilm)
                .collect(Collectors.toMap(Film::getId, Function.identity(), (first, second) -> first, LinkedHashMap::new))
                .values().stream()
                .toList();

        model.addAttribute("playlist", playlist);
        model.addAttribute("films", films);
        model.addAttribute("total", films.size());
        model.addAttribute("editTitle", editTitle);
        model.addAttribute("editError", editError);
        model.addAttribute("openEditModal", openEditModal);
        return "playlist/view";
    }

    private Playlist findActivePlaylist(Integer id)
    {
        return playlistRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Список не найден"));
    }

    private String titleError(String title)
    {
        if (title.isEmpty()) {
            return "Укажите название списка.";
        }
        if (title.length() > MAX_TITLE_LENGTH) {
            return "Название списка не должно превышать " + MAX_TITLE_LENGTH + " символов.";
        }
        return null;
    }
}
