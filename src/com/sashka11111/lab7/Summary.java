package com.sashka11111.lab7;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record Summary(
        String name,
        String email,
        String city,
        String company,
        int posts,
        int todos,
        int completed,
        double doneRatio,
        Optional<Post> longest,
        List<String> openTitles
) {

    public static Summary summarizeBundle(User user, List<Post> posts, List<Todo> todos) {
        Objects.requireNonNull(user);
        Objects.requireNonNull(posts);
        Objects.requireNonNull(todos);

        int completed = (int) todos.stream()
                .filter(Todo::completed)
                .count();

        double doneRatio = todos.isEmpty()
                ? 0
                : completed / (double) todos.size();

        Optional<Post> longest = posts.stream()
                .max(Comparator.comparingInt(post -> post.body().length()));

        List<String> openTitles = List.copyOf(
                todos.stream()
                        .filter(todo -> !todo.completed())
                        .map(Todo::title)
                        .toList()
        );

        return new Summary(
                user.name(),
                user.email(),
                user.city(),
                user.company(),
                posts.size(),
                todos.size(),
                completed,
                doneRatio,
                longest,
                openTitles
        );
    }

    public static SummaryResult summarizeUser(int id) {

        LoadResult result = Main.loadUser(id);

        if (result instanceof ApiFailure failure) {
            return new SummaryFailure(failure);
        }

        LoadOk data = (LoadOk) result;

        Summary summary = summarizeBundle(
                data.user(),
                data.posts(),
                data.todos()
        );

        return new SummaryOk(summary);
    }
}
