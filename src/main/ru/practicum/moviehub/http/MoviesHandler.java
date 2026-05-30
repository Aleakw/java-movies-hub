package ru.practicum.moviehub.http;

import com.google.gson.JsonSyntaxException;
import com.sun.net.httpserver.HttpExchange;
import ru.practicum.moviehub.api.ErrorResponse;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Year;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class MoviesHandler extends BaseHttpHandler {
    private final MoviesStore store;

    public MoviesHandler(MoviesStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange ex) throws IOException {
        String method = ex.getRequestMethod();
        String path = ex.getRequestURI().getPath();

        if ("/movies".equals(path)) {
            handleMoviesPath(ex, method);
            return;
        }

        if (path.startsWith("/movies/")) {
            handleMovieByIdPath(ex, method, path);
            return;
        }

        sendError(ex, 404, "Эндпоинт не найден");
    }

    private void handleMoviesPath(HttpExchange ex, String method) throws IOException {
        if ("GET".equalsIgnoreCase(method)) {
            handleGetMovies(ex);
            return;
        }

        if ("POST".equalsIgnoreCase(method)) {
            handlePostMovie(ex);
            return;
        }

        sendError(ex, 405, "Метод не поддерживается");
    }

    private void handleMovieByIdPath(HttpExchange ex, String method, String path) throws IOException {
        Integer id = parseId(path.substring("/movies/".length()));

        if (id == null) {
            sendError(ex, 400, "Некорректный ID");
            return;
        }

        if ("GET".equalsIgnoreCase(method)) {
            handleGetMovieById(ex, id);
            return;
        }

        if ("DELETE".equalsIgnoreCase(method)) {
            handleDeleteMovie(ex, id);
            return;
        }

        sendError(ex, 405, "Метод не поддерживается");
    }

    private void handleGetMovies(HttpExchange ex) throws IOException {
        String query = ex.getRequestURI().getQuery();

        if (query == null || query.isBlank()) {
            sendObject(ex, 200, store.getAll());
            return;
        }

        Integer year = parseYearQuery(query);
        if (year == null) {
            sendError(ex, 400, "Некорректный параметр запроса — 'year'");
            return;
        }

        sendObject(ex, 200, store.getByYear(year));
    }

    private void handlePostMovie(HttpExchange ex) throws IOException {
        String contentType = ex.getRequestHeaders().getFirst("Content-Type");

        if (contentType == null || !contentType.toLowerCase().contains("application/json")) {
            sendError(ex, 415, "Неподдерживаемый Content-Type");
            return;
        }

        Movie movie;
        try {
            movie = gson.fromJson(readBody(ex), Movie.class);
        } catch (JsonSyntaxException e) {
            sendError(ex, 400, "Некорректный JSON");
            return;
        }

        if (movie == null) {
            sendError(ex, 400, "Некорректный JSON");
            return;
        }

        List<String> details = validateMovie(movie);
        if (!details.isEmpty()) {
            sendObject(ex, 422, new ErrorResponse("Ошибка валидации", details));
            return;
        }

        Movie savedMovie = store.add(movie);
        sendObject(ex, 201, savedMovie);
    }

    private void handleGetMovieById(HttpExchange ex, int id) throws IOException {
        Optional<Movie> movie = store.findById(id);

        if (movie.isPresent()) {
            sendObject(ex, 200, movie.get());
        } else {
            sendError(ex, 404, "Фильм не найден");
        }
    }

    private void handleDeleteMovie(HttpExchange ex, int id) throws IOException {
        if (store.deleteById(id)) {
            sendNoContent(ex);
        } else {
            sendError(ex, 404, "Фильм не найден");
        }
    }

    private String readBody(HttpExchange ex) throws IOException {
        try (InputStream inputStream = ex.getRequestBody()) {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private List<String> validateMovie(Movie movie) {
        List<String> details = new ArrayList<>();

        String title = movie.getTitle();
        if (title == null || title.isBlank()) {
            details.add("название не должно быть пустым");
        } else if (title.length() > 100) {
            details.add("название не должно быть длиннее 100 символов");
        }

        int minYear = 1888;
        int maxYear = Year.now().getValue() + 1;
        if (movie.getYear() < minYear || movie.getYear() > maxYear) {
            details.add("год должен быть между " + minYear + " и " + maxYear);
        }

        return details;
    }

    private Integer parseId(String idText) {
        try {
            return Integer.parseInt(idText);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseYearQuery(String query) {
        String[] parts = query.split("&");

        for (String part : parts) {
            String[] keyAndValue = part.split("=", 2);
            if (keyAndValue.length == 2 && "year".equals(keyAndValue[0])) {
                try {
                    return Integer.parseInt(keyAndValue[1]);
                } catch (NumberFormatException e) {
                    return null;
                }
            }
        }

        return null;
    }
}
