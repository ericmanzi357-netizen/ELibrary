package rw.rp.huye.elibrary.utils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import rw.rp.huye.elibrary.models.Book;

public final class SearchEngine {

    private SearchEngine() {
    }

    /**
     * Smart Tokenized & Fuzzy Search Matcher:
     * Does not require exact name typing. Supports partial word prefixes, multi-term out-of-order queries, and typo tolerance.
     */
    public static boolean matches(Book book, String query) {
        if (query == null || query.trim().isEmpty()) return true;
        if (book == null) return false;

        String normalizedQuery = normalize(query);
        String[] queryTokens = normalizedQuery.split("\\s+");

        String title = normalize(book.getTitle());
        String author = normalize(book.getAuthor());
        String category = normalize(book.getCategory());
        String year = normalize(book.getPublicationYear());
        String desc = normalize(book.getDescription());

        String combinedText = title + " " + author + " " + category + " " + year + " " + desc;

        for (String token : queryTokens) {
            if (token.isEmpty()) continue;
            boolean tokenFound = false;

            // 1. Direct Substring Check
            if (combinedText.contains(token)) {
                tokenFound = true;
            } else {
                // 2. Word Prefix or Fuzzy Match
                for (String word : combinedText.split("\\s+")) {
                    if (word.startsWith(token) || token.startsWith(word) || isFuzzyMatch(token, word)) {
                        tokenFound = true;
                        break;
                    }
                }
            }

            if (!tokenFound) {
                return false;
            }
        }
        return true;
    }

    /**
     * Auto-generates search suggestions from all titles, authors, and categories in the catalog.
     */
    public static List<String> generateAutoCompleteSuggestions(List<Book> books) {
        Set<String> suggestions = new LinkedHashSet<>();
        if (books == null) return new ArrayList<>();

        for (Book book : books) {
            if (book == null) continue;
            if (book.getTitle() != null && !book.getTitle().trim().isEmpty()) {
                suggestions.add(book.getTitle().trim());
            }
            if (book.getAuthor() != null && !book.getAuthor().trim().isEmpty()) {
                suggestions.add(book.getAuthor().trim());
            }
            if (book.getCategory() != null && !book.getCategory().trim().isEmpty()) {
                suggestions.add(book.getCategory().trim());
            }
        }
        return new ArrayList<>(suggestions);
    }

    private static boolean isFuzzyMatch(String token, String word) {
        if (token.length() < 3 || word.length() < 3) return false;
        if (Math.abs(token.length() - word.length()) > 2) return false;
        int distance = levenshteinDistance(token, word);
        return distance <= (token.length() > 5 ? 2 : 1);
    }

    private static int levenshteinDistance(String lhs, String rhs) {
        int len0 = lhs.length() + 1;
        int len1 = rhs.length() + 1;
        int[] cost = new int[len0];
        int[] newcost = new int[len0];

        for (int i = 0; i < len0; i++) cost[i] = i;

        for (int j = 1; j < len1; j++) {
            newcost[0] = j;
            for (int i = 1; i < len0; i++) {
                int match = (lhs.charAt(i - 1) == rhs.charAt(j - 1)) ? 0 : 1;
                int cost_replace = cost[i - 1] + match;
                int cost_insert = cost[i] + 1;
                int cost_delete = newcost[i - 1] + 1;
                newcost[i] = Math.min(Math.min(cost_insert, cost_delete), cost_replace);
            }
            int[] swap = cost;
            cost = newcost;
            newcost = swap;
        }
        return cost[len0 - 1];
    }

    private static String normalize(String text) {
        return text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }
}