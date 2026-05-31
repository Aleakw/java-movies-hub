package ru.practicum.moviehub.http;

import com.google.gson.Gson;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.practicum.moviehub.model.Movie;
import ru.practicum.moviehub.store.MoviesStore;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

public class MoviesApiTest {
    private static final String BASE = "http://localhost:8080";
    private static final String CT_JSON = "application/json; charset=UTF-8";

    private static MoviesServer server;
    private static MoviesStore store;
    private static HttpClient client;
    private static Gson gson;

    @BeforeAll
    static void beforeAll() {
        store = new MoviesStore();
        server = new MoviesServer(store, 8080);
        server.start();

        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(2))
                .build();

        gson = new Gson();
    }

    @BeforeEach
    void beforeEach() {
        store.clear();
    }

    @AfterAll
    static void afterAll() {
        server.stop();
    }

    @Test
    @DisplayName("Вернуть пустой JSON-массив")
    void getMovies_whenEmpty_returnsEmptyArray() throws Exception {
        HttpResponse<String> resp = sendGet("/movies");

        assertEquals(200, resp.statusCode(), "GET /movies должен вернуть 200");
        assertJsonContentType(resp);
        assertEquals("[]", resp.body().trim(), "Должен вернуться пустой JSON-массив");
    }

    @Test
    @DisplayName("Добавить фильм с корректными данными")
    void postMovies_whenValidData_addsMovie() throws Exception {
        HttpResponse<String> resp = sendPost("/movies", "{\"title\":\"Интерстеллар\",\"year\":2014}");

        assertEquals(201, resp.statusCode());
        assertJsonContentType(resp);

        Movie movie = gson.fromJson(resp.body(), Movie.class);
        assertEquals(1, movie.getId());
        assertEquals("Интерстеллар", movie.getTitle());
        assertEquals(2014, movie.getYear());
    }

    @Test
    @DisplayName("Вернуть список фильмов после добавления фильма")
    void getMovies_whenMovieAdded_returnsMovieList() throws Exception {
        sendPost("/movies", "{\"title\":\"Матрица\",\"year\":1999}");

        HttpResponse<String> resp = sendGet("/movies");

        assertEquals(200, resp.statusCode());
        List<Movie> movies = gson.fromJson(resp.body(), new ListOfMoviesTypeToken().getType());
        assertEquals(1, movies.size());
        assertEquals("Матрица", movies.get(0).getTitle());
    }

    @Test
    @DisplayName("Вернуть фильм по ID")
    void getMovieById_whenExists_returnsMovie() throws Exception {
        sendPost("/movies", "{\"title\":\"Начало\",\"year\":2010}");

        HttpResponse<String> resp = sendGet("/movies/1");

        assertEquals(200, resp.statusCode());
        Movie movie = gson.fromJson(resp.body(), Movie.class);
        assertEquals(1, movie.getId());
        assertEquals("Начало", movie.getTitle());
    }

    @Test
    @DisplayName("Удалить фильм по ID")
    void deleteMovie_whenExists_deletesMovie() throws Exception {
        sendPost("/movies", "{\"title\":\"Аватар\",\"year\":2009}");

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies/1"))
                .DELETE()
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(204, resp.statusCode());
        assertEquals("", resp.body());
    }

    @Test
    @DisplayName("Вернуть фильмы только указанного года")
    void getMoviesByYear_returnsOnlyMoviesWithThisYear() throws Exception {
        sendPost("/movies", "{\"title\":\"Фильм 1\",\"year\":2020}");
        sendPost("/movies", "{\"title\":\"Фильм 2\",\"year\":2021}");

        HttpResponse<String> resp = sendGet("/movies?year=2020");

        assertEquals(200, resp.statusCode());
        List<Movie> movies = gson.fromJson(resp.body(), new ListOfMoviesTypeToken().getType());
        assertEquals(1, movies.size());
        assertEquals(2020, movies.get(0).getYear());
    }

    @Test
    @DisplayName("Вернуть 422 при пустом названии фильма")
    void postMovies_whenEmptyTitle_returns422() throws Exception {
        HttpResponse<String> resp = sendPost("/movies", "{\"title\":\"\",\"year\":2020}");

        assertEquals(422, resp.statusCode());
        assertTrue(resp.body().contains("Ошибка валидации"));
        assertTrue(resp.body().contains("название не должно быть пустым"));
    }

    @Test
    @DisplayName("Вернуть 415 при неправильном Content-Type")
    void postMovies_whenWrongContentType_returns415() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .header("Content-Type", "text/plain")
                .POST(HttpRequest.BodyPublishers.ofString("text"))
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(415, resp.statusCode());
    }

    @Test
    @DisplayName("Вернуть 400 при некорректном ID")
    void getMovieById_whenIdIsNotNumber_returns400() throws Exception {
        HttpResponse<String> resp = sendGet("/movies/abc");

        assertEquals(400, resp.statusCode());
        assertTrue(resp.body().contains("Некорректный ID"));
    }

    @Test
    @DisplayName("Вернуть 404, если фильм не найден")
    void getMovieById_whenNotFound_returns404() throws Exception {
        HttpResponse<String> resp = sendGet("/movies/999");

        assertEquals(404, resp.statusCode());
        assertTrue(resp.body().contains("Фильм не найден"));
    }

    @Test
    @DisplayName("Вернуть 400 при некорректном параметре year")
    void getMoviesByYear_whenYearIsNotNumber_returns400() throws Exception {
        HttpResponse<String> resp = sendGet("/movies?year=abc");

        assertEquals(400, resp.statusCode());
        assertTrue(resp.body().contains("Некорректный параметр запроса"));
    }

    @Test
    @DisplayName("Вернуть 405 для неподдерживаемого метода")
    void unsupportedMethod_returns405() throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + "/movies"))
                .PUT(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        assertEquals(405, resp.statusCode());
    }

    private HttpResponse<String> sendGet(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .GET()
                .build();

        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private HttpResponse<String> sendPost(String path, String json) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(BASE + path))
                .header("Content-Type", CT_JSON)
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();

        return client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private void assertJsonContentType(HttpResponse<String> resp) {
        assertEquals(CT_JSON, resp.headers().firstValue("Content-Type").orElse(""));
        assertFalse(resp.body().isBlank());
    }
}