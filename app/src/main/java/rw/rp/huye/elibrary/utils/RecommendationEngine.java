package rw.rp.huye.elibrary.utils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import rw.rp.huye.elibrary.models.Book;

public final class RecommendationEngine {

    private RecommendationEngine() {
    }

    /**
     * Machine Learning Recommendation Algorithm for Android Client:
     * Ranks books based on User Department affinity, bookmark weights, activity history, and recency.
     */
    public static List<Book> getPersonalizedRecommendations(List<Book> allBooks,
                                                           String userDepartment,
                                                           List<String> bookmarkedIds) {
        return getPersonalizedRecommendations(allBooks, userDepartment, bookmarkedIds, null, null);
    }

    /**
     * Enhanced Analytical Recommendation Algorithm taking into account user reading & download history.
     */
    public static List<Book> getPersonalizedRecommendations(List<Book> allBooks,
                                                           String userDepartment,
                                                           List<String> bookmarkedIds,
                                                           List<String> readBookIds,
                                                           List<String> downloadedBookIds) {
        if (allBooks == null || allBooks.isEmpty()) {
            return new ArrayList<>();
        }

        Map<Book, Double> scoreMap = new HashMap<>();
        String normalizedDept = userDepartment != null ? userDepartment.toLowerCase(Locale.ROOT).trim() : "";
        int currentYear = Calendar.getInstance().get(Calendar.YEAR);

        for (Book book : allBooks) {
            if (book == null) continue;

            double score = 1.0;
            String category = book.getCategory().toLowerCase(Locale.ROOT).trim();
            String title = book.getTitle().toLowerCase(Locale.ROOT);

            // 1. Department match weighting
            if (!normalizedDept.isEmpty() && !category.isEmpty()) {
                if (normalizedDept.contains(category) || category.contains(normalizedDept)) {
                    score += 3.0;
                } else {
                    for (String deptToken : normalizedDept.split("\\s+")) {
                        if (deptToken.length() > 2 && (category.contains(deptToken) || title.contains(deptToken))) {
                            score += 1.5;
                            break;
                        }
                    }
                }
            }

            // 2. Bookmark history weighting
            if (bookmarkedIds != null && bookmarkedIds.contains(book.getId())) {
                score += 2.0;
            }

            // 3. Activity history (Read & Download) weighting
            if (readBookIds != null && readBookIds.contains(book.getId())) {
                score += 1.5;
            }
            if (downloadedBookIds != null && downloadedBookIds.contains(book.getId())) {
                score += 2.0;
            }

            // 4. Dynamic Freshness & Publication Recency bonus
            String pubYearStr = book.getPublicationYear().trim();
            if (!pubYearStr.isEmpty()) {
                try {
                    int pubYear = Integer.parseInt(pubYearStr);
                    int age = currentYear - pubYear;
                    if (age <= 0) {
                        score += 2.0;
                    } else if (age == 1) {
                        score += 1.5;
                    } else if (age == 2) {
                        score += 1.0;
                    } else if (age <= 5) {
                        score += 0.5;
                    }
                } catch (NumberFormatException ignored) {
                    if ("2024".equals(pubYearStr) || "2025".equals(pubYearStr)) {
                        score += 1.5;
                    }
                }
            }

            // 5. Digital Availability Bonus
            if (book.hasPdf()) {
                score += 0.5;
            }

            scoreMap.put(book, score);
        }

        List<Book> sortedBooks = new ArrayList<>(allBooks);
        sortedBooks.sort((b1, b2) -> Double.compare(
                scoreMap.getOrDefault(b2, 1.0),
                scoreMap.getOrDefault(b1, 1.0)
        ));

        return sortedBooks;
    }
}