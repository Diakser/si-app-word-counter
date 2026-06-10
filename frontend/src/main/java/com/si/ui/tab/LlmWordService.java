package com.si.ui.tab;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class LlmWordService {

    private static final String MODEL = "gemini-3.5-flash";
    private static final String API_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/" + MODEL + ":generateContent";

    private final HttpClient httpClient = HttpClient.newHttpClient();

    public List<WordCountResult> analyzeText(String inputText) {
        if (inputText == null || inputText.isBlank()) {
            return List.of();
        }

        String apiKey = System.getenv("GEMINI_API_KEY");

        if (apiKey == null || apiKey.isBlank()) {
            throw new RuntimeException("Brak zmiennej środowiskowej GEMINI_API_KEY.");
        }

        String prompt = buildPrompt(inputText);
        String requestBody = buildRequestBody(prompt);

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new RuntimeException("Błąd API Gemini: " + response.statusCode() + "\n" + response.body());
            }

            String llmText = extractTextFromGeminiResponse(response.body());

            return parseWordCounts(llmText);

        } catch (IOException e) {
            throw new RuntimeException("Błąd połączenia z LLM: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Przerwano połączenie z LLM: " + e.getMessage(), e);
        }
    }

    private String buildPrompt(String inputText) {
        return """
                Przeanalizuj tekst w dowolnym języku.

                Zadanie:
                - sprowadź każde słowo do formy podstawowej,
                - czasowniki sprowadź do bezokolicznika,
                - rzeczowniki sprowadź do mianownika liczby pojedynczej,
                - przymiotniki sprowadź do formy podstawowej,
                - połącz odmiany tego samego słowa w jeden wynik,
                - policz, ile razy każde słowo występuje po normalizacji.

                Przykłady:
                "psa", "psu", "psem", "pies" => "pies"
                "robiłem", "robię", "robił" => "robić"
                "ładnego", "ładna", "ładne" => "ładny"

                Nie licz:
                - znaków interpunkcyjnych,
                - pustych elementów.

                Odpowiedz wyłącznie w formacie:
                słowo;liczba

                Nie dodawaj komentarzy, numeracji, tabel markdown ani wyjaśnień.

                Tekst:
                """ + inputText;
    }

    private String buildRequestBody(String prompt) {
        String escapedPrompt = escapeJson(prompt);

        return """
                {
                  "contents": [
                    {
                      "parts": [
                        {
                          "text": "%s"
                        }
                      ]
                    }
                  ],
                  "generationConfig": {
                    "temperature": 0.1
                  }
                }
                """.formatted(escapedPrompt);
    }

    private String extractTextFromGeminiResponse(String json) {
        String marker = "\"text\":";
        int markerIndex = json.indexOf(marker);

        if (markerIndex == -1) {
            throw new RuntimeException("Nie udało się odczytać pola text z odpowiedzi Gemini:\n" + json);
        }

        int firstQuote = json.indexOf("\"", markerIndex + marker.length());
        int secondQuote = findClosingQuote(json, firstQuote + 1);

        if (firstQuote == -1 || secondQuote == -1) {
            throw new RuntimeException("Niepoprawny format odpowiedzi Gemini:\n" + json);
        }

        String rawText = json.substring(firstQuote + 1, secondQuote);
        return unescapeJson(rawText);
    }

    private int findClosingQuote(String text, int startIndex) {
        boolean escaped = false;

        for (int i = startIndex; i < text.length(); i++) {
            char c = text.charAt(i);

            if (escaped) {
                escaped = false;
            } else if (c == '\\') {
                escaped = true;
            } else if (c == '"') {
                return i;
            }
        }

        return -1;
    }

    private List<WordCountResult> parseWordCounts(String llmText) {
        Map<String, Integer> counts = new LinkedHashMap<>();

        String[] lines = llmText.split("\\R");

        for (String line : lines) {
            String cleanedLine = line.trim();

            if (cleanedLine.isBlank()) {
                continue;
            }

            if (!cleanedLine.contains(";")) {
                continue;
            }

            String[] parts = cleanedLine.split(";");

            if (parts.length < 2) {
                continue;
            }

            String word = parts[0].trim().toLowerCase();
            String countText = parts[1].trim().replaceAll("[^0-9]", "");

            if (word.isBlank() || countText.isBlank()) {
                continue;
            }

            int count = Integer.parseInt(countText);
            counts.put(word, counts.getOrDefault(word, 0) + count);
        }

        List<WordCountResult> results = new ArrayList<>();

        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            results.add(new WordCountResult(entry.getKey(), entry.getValue()));
        }

        results.sort(
                Comparator.comparingInt(WordCountResult::getCount)
                        .reversed()
                        .thenComparing(WordCountResult::getWord)
        );

        return results;
    }

    private String escapeJson(String text) {
        return text
                .replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private String unescapeJson(String text) {
        return text
                .replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\");
    }
}