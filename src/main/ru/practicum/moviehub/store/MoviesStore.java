package ru.practicum.moviehub.store;

import ru.practicum.moviehub.model.Movie;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class MoviesStore {
    private final Map<Integer, Movie> movies = new HashMap<>();
    private int nextId = 1;

    public synchronized List<Movie> getAll() {
        return new ArrayList<>(movies.values());
    }

    public synchronized List<Movie> getByYear(int year) {
        List<Movie> result = new ArrayList<>();

        for (Movie movie : movies.values()) {
            if (movie.getYear() == year) {
                result.add(movie);
            }
        }

        return result;
    }

    public synchronized Movie add(Movie movie) {
        int id = nextId++;
        Movie savedMovie = new Movie(id, movie.getTitle(), movie.getYear());
        movies.put(id, savedMovie);
        return savedMovie;
    }

    public synchronized Optional<Movie> findById(int id) {
        return Optional.ofNullable(movies.get(id));
    }

    public synchronized boolean deleteById(int id) {
        return movies.remove(id) != null;
    }

    public synchronized void clear() {
        movies.clear();
        nextId = 1;
    }
}
