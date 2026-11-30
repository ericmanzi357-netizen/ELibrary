package rw.rp.huye.elibrary.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import rw.rp.huye.elibrary.fragments.HomeFragment;
import rw.rp.huye.elibrary.models.Book;

public final class LibraryAssistant {

    private static final int MAX_RESULTS = 3;
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "a", "about", "an", "and", "are", "book", "books", "can", "do", "find",
            "available", "catalog", "for", "have", "i", "in", "is", "latest", "library",
            "me", "of", "on", "please", "recent", "resource", "resources", "show", "the",
            "there", "to", "what", "where", "which", "with", "you", "give", "list", "tell"
    ));

    private LibraryAssistant() {
    }

    public static String getWelcomeMessage(String name, String role, String year, String department) {
        String greetingPrefix = HomeFragment.getTimeBasedGreetingPrefix();
        String safeName = (name == null || name.trim().isEmpty()) ? "Library Member" : name.trim();

        if ("ROLE_LIBRARIAN".equalsIgnoreCase(role)) {
            return greetingPrefix + "Administrator " + safeName + "! 🏛️ I am your RP Huye Library Admin AI. Ask me about pending approvals, student submission reviews, catalog management, or circulation stats.";
        } else if ("ROLE_STAFF".equalsIgnoreCase(role)) {
            return greetingPrefix + "Professor " + safeName + "! 👨‍🏫 I am your Academic Faculty AI Assistant. Ask me about uploading lecture notes, course textbooks, or department reading lists.";
        } else if ("Y4".equalsIgnoreCase(year)) {
            return greetingPrefix + safeName + "! 🎓 As a Year 4 student, ask me about Capstone Project guidelines, course textbook recommendations, or downloadable engineering PDFs.";
        } else if ("Y3".equalsIgnoreCase(year)) {
            return greetingPrefix + safeName + "! 🎓 As a Year 3 student, ask me about Final Year Project submission guidelines, course book recommendations, or digital resources.";
        } else {
            return greetingPrefix + safeName + "! 📚 I am your AI Library Assistant. Ask me for course textbook recommendations, digital reading guidance, or catalog searches.";
        }
    }

    public static String answerCommonQuestion(String query) {
        return answerCommonQuestion(query, "ROLE_STUDENT", "Y1");
    }

    public static String answerCommonQuestion(String query, String userRole, String userYear) {
        String text = normalize(query).trim();
        if (text.isEmpty()) return null;

        if (containsAny(text, "hello", "hey", "good morning", "good afternoon", "good evening") || hasWord(text, "hi")) {
            if ("ROLE_LIBRARIAN".equalsIgnoreCase(userRole)) {
                return "Hello Administrator! How can I assist with library operations or pending approvals today?";
            } else if ("ROLE_STAFF".equalsIgnoreCase(userRole)) {
                return "Greetings Professor! How can I assist with your course textbooks or lecture notes today?";
            } else {
                return "Hello! I am ready to help you find course textbooks or answer library questions.";
            }
        }

        if (containsAny(text, "my role", "who am i", "my account", "my level")) {
            if ("ROLE_LIBRARIAN".equalsIgnoreCase(userRole)) {
                return "You are logged in as a Librarian Administrator with full catalog management and approval privileges.";
            } else if ("ROLE_STAFF".equalsIgnoreCase(userRole)) {
                return "You are logged in as Academic Staff. You can upload Textbooks and Lecture Notes for your department.";
            } else {
                String level = (userYear == null || "N/A".equalsIgnoreCase(userYear)) ? "Student" : userYear + " Student";
                return "You are logged in as a " + level + ". You have digital access to all library textbooks and resources.";
            }
        }

        if (containsAny(text, "submit", "upload", "capstone", "final year project", "lecture note")) {
            if ("ROLE_LIBRARIAN".equalsIgnoreCase(userRole)) {
                return "As a Librarian, you can review and approve pending student submissions in Librarian Control Center -> Pending Approvals, or publish new textbooks directly in Catalog Management.";
            } else if ("ROLE_STAFF".equalsIgnoreCase(userRole)) {
                return "As Academic Staff, you are authorized to upload Textbooks and Lecture Notes via Profile -> Submit Academic Document.";
            } else if ("Y4".equalsIgnoreCase(userYear)) {
                return "As a Year 4 student, your account is authorized to submit your Capstone Project via Profile -> Submit Academic Document. (Year 3 students submit Final Year Projects).";
            } else if ("Y3".equalsIgnoreCase(userYear)) {
                return "As a Year 3 student, your account is authorized to submit your Final Year Project via Profile -> Submit Academic Document. (Year 4 students submit Capstone Projects).";
            } else {
                return "Document submission is restricted to Year 3 students (Final Year Projects), Year 4 students (Capstone Projects), and Academic Staff (Textbooks & Lecture Notes).";
            }
        }

        if (containsAny(text, "opening hours", "open hours", "what time", "what are the hours",
                "when does", "when is the library open",
                "where is", "library location", "contact", "phone number", "email address")) {
            return "I don't have confirmed hours or contact details. Please check with the RP Huye library desk.";
        }

        if (containsAny(text, "return", "give back", "borrow", "borrowing", "checkout")) {
            return "Physical book borrowing features have been updated. All library textbooks are available for digital reading (Read Online) and Download!";
        }

        if (containsAny(text, "download", "read online", "read a pdf", "open a pdf", "pdf", "pdfs")) {
            return "To read or download a PDF textbook, tap any book card in Explore or My Library and choose Read Online or Download.";
        }

        if (containsAny(text, "what can you do", "help me", "help")) {
            if ("ROLE_LIBRARIAN".equalsIgnoreCase(userRole)) {
                return "I can assist you with catalog searches, pending submission reviews, and circulation desk guidelines.";
            } else if ("ROLE_STAFF".equalsIgnoreCase(userRole)) {
                return "I can suggest course textbooks, guide you through uploading lecture notes, or search library resources.";
            } else {
                return "I can recommend textbooks for your department, answer submission rules, and find course PDFs.";
            }
        }
        return null;
    }

    public static String answerCatalogQuestion(String query, List<Book> books) {
        if (books == null || books.isEmpty()) {
            return "I couldn't find any published resources in the catalog.";
        }

        List<String> terms = queryTerms(query);
        List<BookMatch> matches = new ArrayList<>();
        String rawQuery = normalize(query);

        for (Book book : books) {
            if (book == null) continue;
            int score = score(book, terms, rawQuery);
            if (score > 0 || terms.isEmpty()) {
                matches.add(new BookMatch(book, score));
            }
        }
        if (matches.isEmpty()) {
            return "I couldn't find a match. Try a title, author, or subject such as Electrical, Energy, or Civil.";
        }

        Collections.sort(matches, Comparator.comparingInt((BookMatch match) -> match.score).reversed());
        StringBuilder response = new StringBuilder("Here are matching resources in the RP Huye catalog:");
        int count = Math.min(MAX_RESULTS, matches.size());
        for (int i = 0; i < count; i++) {
            Book book = matches.get(i).book;
            response.append("\n- ").append(valueOr(book.getTitle(), "Untitled"));
            if (!isEmpty(book.getAuthor())) response.append(" by ").append(book.getAuthor());
            if (!isEmpty(book.getCategory())) response.append(" [").append(book.getCategory()).append("]");
        }
        return response.toString();
    }

    public static String answerQuery(String query, List<Book> books, String userDepartment, String userYear, String userRole) {
        String commonAnswer = answerCommonQuestion(query, userRole, userYear);
        if (commonAnswer != null) return commonAnswer;

        String text = normalize(query).trim();
        if (containsAny(text, "recommend", "suggestion", "suggest", "what should i read", "recommendation", "for me")) {
            List<Book> recommended = RecommendationEngine.getPersonalizedRecommendations(books, userDepartment, null);
            if (recommended.isEmpty()) {
                return "I couldn't find any recommendations for your department in the current catalog.";
            }
            String contextHeader = ("ROLE_STAFF".equalsIgnoreCase(userRole))
                    ? "✨ Top Recommended Teaching & Reference Materials"
                    : "✨ Top Recommended Textbooks for " + (isEmpty(userDepartment) ? "your studies" : userDepartment);

            StringBuilder sb = new StringBuilder(contextHeader + ":\n");
            int count = Math.min(3, recommended.size());
            for (int i = 0; i < count; i++) {
                Book b = recommended.get(i);
                sb.append("\n• ").append(valueOr(b.getTitle(), "Untitled"))
                        .append(" by ").append(valueOr(b.getAuthor(), "Unknown Author"));
                if (!isEmpty(b.getCategory())) sb.append(" [").append(b.getCategory()).append("]");
            }
            return sb.toString();
        }

        return answerCatalogQuestion(query, books);
    }

    private static int score(Book book, List<String> terms, String rawQuery) {
        String title = normalize(book.getTitle());
        String author = normalize(book.getAuthor());
        String category = normalize(book.getCategory());
        String description = normalize(book.getDescription());

        int score = 0;
        if (!rawQuery.isEmpty()) {
            if (title.contains(rawQuery)) score += 6;
            if (author.contains(rawQuery)) score += 5;
            if (category.contains(rawQuery)) score += 5;
        }

        for (String term : terms) {
            if (title.contains(term)) score += 4;
            if (author.contains(term)) score += 3;
            if (category.contains(term)) score += 3;
            if (description.contains(term)) score += 1;
        }
        return score;
    }

    private static List<String> queryTerms(String query) {
        List<String> terms = new ArrayList<>();
        for (String word : normalize(query).split("\\s+")) {
            if (word.length() > 1 && !STOP_WORDS.contains(word) && !terms.contains(word)) {
                terms.add(word);
            }
        }
        return terms;
    }

    private static boolean containsAny(String text, String... phrases) {
        for (String phrase : phrases) {
            if (text.contains(phrase)) return true;
        }
        return false;
    }

    private static boolean hasWord(String text, String word) {
        return Arrays.asList(text.split("\\s+")).contains(word);
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
    }

    private static boolean isEmpty(String value) {
        return value == null || value.trim().isEmpty();
    }

    private static String valueOr(String value, String fallback) {
        return isEmpty(value) ? fallback : value.trim();
    }

    private static final class BookMatch {
        private final Book book;
        private final int score;

        private BookMatch(Book book, int score) {
            this.book = book;
            this.score = score;
        }
    }
}