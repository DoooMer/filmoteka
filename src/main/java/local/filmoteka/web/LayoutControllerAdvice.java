package local.filmoteka.web;

import jakarta.servlet.http.HttpServletRequest;
import local.filmoteka.dao.Film;
import local.filmoteka.repositories.FilmRepository;
import local.filmoteka.repositories.PlaylistRepository;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@ControllerAdvice
public class LayoutControllerAdvice {

    private final FilmRepository filmRepository;

    private final PlaylistRepository playlistRepository;

    public LayoutControllerAdvice(FilmRepository filmRepository, PlaylistRepository playlistRepository) {
        this.filmRepository = filmRepository;
        this.playlistRepository = playlistRepository;
    }

    @ModelAttribute("breadcrumbs")
    public List<Breadcrumb> breadcrumbs(HttpServletRequest request) {
        List<Breadcrumb> crumbs = new ArrayList<>();
        String path = request.getRequestURI();
        String[] parts = path.split("/");

        String filmsUrl = request.getContextPath() + "/";

        if (path.equals("/") || path.isEmpty()) {
            crumbs.add(new Breadcrumb("Фильмы"));
            return crumbs;
        }
        if (path.equals("/search")) {
            crumbs.add(new Breadcrumb("Поиск"));
            return crumbs;
        }
        if (path.equals("/_import")) {
            crumbs.add(new Breadcrumb("Импорт"));
            return crumbs;
        }
        if (isListsPath(path)) {
            String playlistsUrl = request.getContextPath() + "/playlist";
            if (path.equals("/playlist") || path.equals("/lists") || path.equals("/playlists")) {
                crumbs.add(new Breadcrumb("Списки"));
            } else {
                crumbs.add(new Breadcrumb("Списки", playlistsUrl));
                String playlistTitle = parseId(parts[2])
                        .flatMap(playlistRepository::findById)
                        .filter(playlist -> playlist.getDeletedAt() == null)
                        .map(playlist -> playlist.getTitle())
                        .orElse("Список #" + parts[2]);
                crumbs.add(new Breadcrumb(playlistTitle));
            }
            return crumbs;
        }

        if (parts.length > 1 && "disk".equals(parts[1]) && parts.length > 2) {
            crumbs.add(new Breadcrumb("Фильмы", filmsUrl));
            crumbs.add(new Breadcrumb("Диск " + parts[2]));
            return crumbs;
        }

        if (parts.length > 1 && "film".equals(parts[1]) && parts.length > 2) {
            crumbs.add(new Breadcrumb("Фильмы", filmsUrl));
            String suffix = parts.length > 3 ? parts[3] : null;
            if ("add".equals(parts[2])) {
                crumbs.add(new Breadcrumb("Добавление"));
                return crumbs;
            }
            Optional<Film> film = parseId(parts[2]).flatMap(filmRepository::findById);
            String filmTitle = film.map(Film::getTitle).orElse("Фильм #" + parts[2]);
            String filmUrl = filmsUrl + "film/" + parts[2];
            if (suffix == null) {
                crumbs.add(new Breadcrumb(filmTitle));
            } else if ("links".equals(suffix) && parts.length > 4) {
                crumbs.add(new Breadcrumb(filmTitle, filmUrl));
                crumbs.add(new Breadcrumb(labelForSuffix(parts[4])));
            } else {
                crumbs.add(new Breadcrumb(filmTitle, filmUrl));
                crumbs.add(new Breadcrumb(labelForSuffix(suffix)));
            }
            return crumbs;
        }

        if (parts.length > 1 && "links".equals(parts[1]) && parts.length > 3 && "edit".equals(parts[3])) {
            crumbs.add(new Breadcrumb("Фильмы", filmsUrl));
            crumbs.add(new Breadcrumb("Изменение ссылки"));
            return crumbs;
        }

        crumbs.add(new Breadcrumb("Фильмы", filmsUrl));
        return crumbs;
    }

    @ModelAttribute("activeMenu")
    public String activeMenu(HttpServletRequest request) {
        String path = request.getRequestURI();
        if (path.equals("/film/add")) {
            return "add";
        }
        if (path.equals("/search")) {
            return "search";
        }
        if (isListsPath(path)) {
            return "lists";
        }
        return "films";
    }

    private boolean isListsPath(String path) {
        return path.equals("/playlist") || path.startsWith("/playlist/")
                || path.equals("/lists") || path.startsWith("/lists/")
                || path.equals("/playlists") || path.startsWith("/playlists/");
    }

    private String labelForSuffix(String suffix) {
        return switch (suffix) {
            case "add" -> "Добавление";
            case "edit" -> "Редактирование";
            case "rent" -> "Передача";
            case "links" -> "Ссылки";
            case "create" -> "Создание";
            case "update" -> "Обновление";
            case "back" -> "Возврат";
            default -> suffix;
        };
    }

    private Optional<Integer> parseId(String value) {
        try {
            return Optional.of(Integer.parseInt(value));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
