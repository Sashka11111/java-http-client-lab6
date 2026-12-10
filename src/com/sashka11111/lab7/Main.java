package com.sashka11111.lab7;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.List;

sealed interface LoadResult permits LoadOk, ApiFailure {}

sealed interface ReadResult permits JsonOk, ApiFailure {}

sealed interface JsonResult permits ParsedJson, ApiFailure {}

sealed interface ApiFailure extends LoadResult, ReadResult, JsonResult
        permits BadId, RequestFailed, HttpFailed, ParseFailed {}

record BadId(String value) implements ApiFailure {}

record RequestFailed(String message) implements ApiFailure {}

record HttpFailed(int statusCode) implements ApiFailure {}

record ParseFailed(String message) implements ApiFailure {}

record JsonOk(String json) implements ReadResult {}

record ParsedJson(JsonNode json) implements JsonResult {}

record User(
        int id,
        String name,
        String email,
        String city,
        String company) {}

record Post(
        int userId,
        int id,
        String title,
        String body) {}

record Todo(
        int userId,
        int id,
        String title,
        boolean completed) {}

record LoadOk(
        User user,
        List<Post> posts,
        List<Todo> todos) implements LoadResult {}

public class Main {

    private static final String BASE_URL =
            "https://jsonplaceholder.typicode.com";

    private static final HttpClient api = HttpClient.newHttpClient();

    private static final ObjectMapper mapper = new ObjectMapper();

    static ReadResult readJson(String url) {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();

        try {
            var response = api.send(request, BodyHandlers.ofString());

            int status = response.statusCode();

            if (status < 200 || status >= 300) {
                return new HttpFailed(status);
            }

            return new JsonOk(response.body());

        } catch (IOException e) {
            return new RequestFailed(e.getMessage());

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new RequestFailed(e.getMessage());
        }
    }

    static JsonResult parseJson(String url) {
        ReadResult result = readJson(url);

        if (result instanceof ApiFailure failure) {
            return failure;
        }

        try {
            String json = ((JsonOk) result).json();
            return new ParsedJson(mapper.readTree(json));

        } catch (Exception e) {
            return new ParseFailed(e.getMessage());
        }
    }

    static boolean isText(JsonNode node) {
        return node != null && node.isTextual();
    }

    static boolean isNumber(JsonNode node) {
        return node != null && node.isNumber();
    }

    static boolean isValidUser(JsonNode node) {
        return node.isObject()
                && isNumber(node.get("id"))
                && isText(node.get("name"))
                && isText(node.get("email"))
                && node.path("address").isObject()
                && isText(node.path("address").get("city"))
                && node.path("company").isObject()
                && isText(node.path("company").get("name"));
    }

    static boolean isValidPost(JsonNode node) {
        return node.isObject()
                && isNumber(node.get("userId"))
                && isNumber(node.get("id"))
                && isText(node.get("title"))
                && isText(node.get("body"));
    }

    static boolean isValidTodo(JsonNode node) {
        return node.isObject()
                && isNumber(node.get("userId"))
                && isNumber(node.get("id"))
                && isText(node.get("title"))
                && node.has("completed")
                && node.get("completed").isBoolean();
    }

    static LoadResult loadUser(int id) {

        if (id <= 0) {
            return new BadId(String.valueOf(id));
        }

        JsonResult userResult = parseJson(BASE_URL + "/users/" + id);

        if (userResult instanceof ApiFailure failure) {
            return failure;
        }

        JsonNode userJson = ((ParsedJson) userResult).json();

        if (!isValidUser(userJson)) {
            return new ParseFailed("Невірна структура користувача");
        }

        User user = new User(
                userJson.get("id").asInt(),
                userJson.get("name").asText(),
                userJson.get("email").asText(),
                userJson.path("address").get("city").asText(),
                userJson.path("company").get("name").asText()
        );

        JsonResult postsResult = parseJson(
                BASE_URL + "/posts?userId=" + id
        );

        if (postsResult instanceof ApiFailure failure) {
            return failure;
        }

        JsonNode postsJson = ((ParsedJson) postsResult).json();

        if (!postsJson.isArray()) {
            return new ParseFailed("Дані дописів не є масивом");
        }

        List<Post> posts = new ArrayList<>();

        for (JsonNode post : postsJson) {

            if (!isValidPost(post)) {
                return new ParseFailed("Невірна структура допису");
            }

            posts.add(new Post(
                    post.get("userId").asInt(),
                    post.get("id").asInt(),
                    post.get("title").asText(),
                    post.get("body").asText()
            ));
        }

        JsonResult todosResult = parseJson(
                BASE_URL + "/todos?userId=" + id
        );

        if (todosResult instanceof ApiFailure failure) {
            return failure;
        }

        JsonNode todosJson = ((ParsedJson) todosResult).json();

        if (!todosJson.isArray()) {
            return new ParseFailed("Дані завдань не є масивом");
        }

        List<Todo> todos = new ArrayList<>();

        for (JsonNode todo : todosJson) {

            if (!isValidTodo(todo)) {
                return new ParseFailed("Невірна структура завдання");
            }

            todos.add(new Todo(
                    todo.get("userId").asInt(),
                    todo.get("id").asInt(),
                    todo.get("title").asText(),
                    todo.get("completed").asBoolean()
            ));
        }

        return new LoadOk(user, posts, todos);
    }
    public static void main(String[] args) {

        int id = 1;

        if (args.length > 0) {
            try {
                id = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.out.println("Некоректний ID");
                System.exit(1);
            }
        }

        SummaryResult result = Summary.summarizeUser(id);

        if (result instanceof SummaryFailure failure) {
            System.out.println("Помилка: " + failure.failure());
            System.exit(1);
        }

        Summary summary = ((SummaryOk) result).summary();

        System.out.println("Ім'я: " + summary.name());
        System.out.println("Email: " + summary.email());
        System.out.println("Місто: " + summary.city());
        System.out.println("Компанія: " + summary.company());

        System.out.println("\nКількість дописів: " + summary.posts());
        System.out.println("Кількість завдань: " + summary.todos());
        System.out.println("Виконано завдань: " + summary.completed());

        System.out.println("Відсоток виконання: "
                + summary.doneRatio() * 100 + "%");

        System.out.println("\nНайдовший допис:");

        summary.longest().ifPresent(post -> {
            System.out.println("Заголовок: " + post.title());
            System.out.println("Довжина: " + post.body().length());
        });

        System.out.println("\nНевиконані завдання:");

        for (String title : summary.openTitles()) {
            System.out.println("- " + title);
        }
    }
}
