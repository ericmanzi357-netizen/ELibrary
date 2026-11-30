package rw.rp.huye.elibrary;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import rw.rp.huye.elibrary.models.Book;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BookUnitTest {

    @Test
    public void bookModel_initialization_isCorrect() {
        Book book = new Book(
                "1",
                "Electrical Circuit Analysis",
                "J. O. Mutabazi",
                "Electrical",
                "2024",
                "5.4 MB",
                "350",
                "Description",
                100
        );

        assertEquals("1", book.getId());
        assertEquals("Electrical Circuit Analysis", book.getTitle());
        assertEquals("J. O. Mutabazi", book.getAuthor());
        assertEquals("Electrical", book.getCategory());
        assertEquals("2024", book.getPublicationYear());
        assertEquals("5.4 MB", book.getFileSize());
        assertEquals("350", book.getPages());
        assertEquals("Description", book.getDescription());
        assertEquals(100, book.getCoverDrawableRes());
        assertFalse(book.isBookmarked());
    }

    @Test
    public void bookBookmarkState_toggle_worksCorrectly() {
        Book book = new Book("2", "Solar Energy", "A. Mutabazi", "Energy", "2023", "12 MB", "200", "Desc", 0);
        assertFalse(book.isBookmarked());

        book.setBookmarked(true);
        assertTrue(book.isBookmarked());

        book.setBookmarked(false);
        assertFalse(book.isBookmarked());
    }

    @Test
    public void bookFiltering_byCategoryAndQuery_isAccurate() {
        List<Book> books = new ArrayList<>();
        books.add(new Book("1", "Electrical Circuit Analysis", "J. O. Mutabazi", "Electrical", "2024", "5.4 MB", "350", "Desc", 0));
        books.add(new Book("2", "Solar Energy Systems", "A. Mutabazi", "Energy", "2023", "12.1 MB", "280", "Desc", 0));

        List<Book> electricalOnly = new ArrayList<>();
        for (Book b : books) {
            if ("Electrical".equalsIgnoreCase(b.getCategory())) {
                electricalOnly.add(b);
            }
        }

        assertEquals(1, electricalOnly.size());
        assertEquals("Electrical Circuit Analysis", electricalOnly.get(0).getTitle());
    }

    @Test
    public void onboardingItemModel_initialization_isCorrect() {
        rw.rp.huye.elibrary.models.OnboardingItem item = new rw.rp.huye.elibrary.models.OnboardingItem(
                "DISCOVER",
                "Discover books for your studies",
                "Access hundreds of digital textbooks",
                101
        );

        assertEquals("DISCOVER", item.getBadgeText());
        assertEquals("Discover books for your studies", item.getTitleText());
        assertEquals("Access hundreds of digital textbooks", item.getDescriptionText());
        assertEquals(101, item.getImageResId());
    }

    @Test
    public void searchQuery_filtering_matchesTitleAndAuthorCaseInsensitively() {
        List<Book> books = new ArrayList<>();
        books.add(new Book("1", "Electrical Circuit Analysis", "J. O. Mutabazi", "Electrical", "2024", "5.4 MB", "350", "Desc", 0));
        books.add(new Book("2", "Solar Energy Systems", "A. Mutabazi", "Energy", "2023", "12.1 MB", "280", "Desc", 0));

        String query = "MUTABAZI";
        List<Book> matching = new ArrayList<>();
        for (Book b : books) {
            if (b.getTitle().toLowerCase().contains(query.toLowerCase()) ||
                b.getAuthor().toLowerCase().contains(query.toLowerCase())) {
                matching.add(b);
            }
        }

        assertEquals(2, matching.size());
    }

    @Test
    public void bookCrudOperations_addUpdateDelete_modifiesListCorrectly() {
        List<Book> books = new ArrayList<>();
        Book book1 = new Book("10", "Data Structures", "A. Mugisha", "ICT", "2024", "4 MB", "200", "Desc", 0);
        books.add(book1);
        assertEquals(1, books.size());

        // Update
        Book updatedBook1 = new Book("10", "Advanced Data Structures", "A. Mugisha", "ICT", "2024", "5 MB", "250", "Updated Desc", 0);
        books.set(0, updatedBook1);
        assertEquals("Advanced Data Structures", books.get(0).getTitle());

        // Delete
        books.remove(0);
        assertTrue(books.isEmpty());
    }

    @Test
    public void recommendationEngine_departmentRanking_ranksMatchingDepartmentFirst() {
        List<Book> books = new ArrayList<>();
        Book book1 = new Book("1", "Solar Systems", "Author A", "Energy", "2023", "5 MB", "200", "Desc", 0);
        Book book2 = new Book("2", "Electrical Circuits", "Author B", "Electrical", "2024", "6 MB", "300", "Desc", 0);
        books.add(book1);
        books.add(book2);

        List<Book> recommended = rw.rp.huye.elibrary.utils.RecommendationEngine.getPersonalizedRecommendations(
                books,
                "Electrical Engineering",
                new ArrayList<>()
        );

        assertEquals(2, recommended.size());
        assertEquals("Electrical Circuits", recommended.get(0).getTitle());
    }

    @Test
    public void bookModel_equalityAndHashCode_basedOnId() {
        Book bookA1 = new Book("100", "Title A", "Author A", "ICT", "2024", "1 MB", "10", "Desc", 0);
        Book bookA2 = new Book("100", "Title A Updated", "Author A", "ICT", "2024", "1 MB", "10", "Desc", 0);
        Book bookB = new Book("101", "Title B", "Author B", "ICT", "2024", "1 MB", "10", "Desc", 0);

        assertEquals(bookA1, bookA2);
        assertEquals(bookA1.hashCode(), bookA2.hashCode());
        assertFalse(bookA1.equals(bookB));
    }

    @Test
    public void bookModel_nullGetters_returnsFallbackStrings() {
        Book bookWithNulls = new Book(null, null, null, null, null, null, null, null, 0);

        assertEquals("", bookWithNulls.getId());
        assertEquals("", bookWithNulls.getTitle());
        assertEquals("", bookWithNulls.getAuthor());
        assertEquals("", bookWithNulls.getCategory());
        assertEquals("", bookWithNulls.getPublicationYear());
        assertEquals("", bookWithNulls.getDescription());
    }

    @Test
    public void recommendationEngine_multiFactorScoring_handlesNullsAndActivity() {
        List<Book> books = new ArrayList<>();
        Book nullCategoryBook = new Book("1", "Physics Guide", "Author P", null, "2020", "2 MB", "50", "Desc", 0);
        Book activeBook = new Book("2", "Advanced ICT", "Author I", "ICT", "2025", "5 MB", "100", "Desc", 0, true, "5000", "PUBLIC");
        books.add(nullCategoryBook);
        books.add(activeBook);

        List<String> bookmarks = new ArrayList<>();
        bookmarks.add("2");
        List<String> reads = new ArrayList<>();
        reads.add("2");

        List<Book> recommended = rw.rp.huye.elibrary.utils.RecommendationEngine.getPersonalizedRecommendations(
                books,
                "ICT Department",
                bookmarks,
                reads,
                null
        );

        assertEquals(2, recommended.size());
        assertEquals("Advanced ICT", recommended.get(0).getTitle());
    }

    @Test
    public void libraryAssistant_multiIntentQueries_returnsRelevantAnswers() {
        List<Book> books = new ArrayList<>();
        books.add(new Book("1", "Electrical Circuits", "J. Mutabazi", "Electrical", "2024", "5 MB", "100", "Circuit analysis", 0, true, "1000", "PUBLIC"));

        String greeting = rw.rp.huye.elibrary.utils.LibraryAssistant.answerQuery("Hello AI assistant", books, "Electrical", "Y3", "ROLE_STUDENT");
        assertTrue(greeting.contains("Hello"));

        String capstoneInfo = rw.rp.huye.elibrary.utils.LibraryAssistant.answerQuery("How do I submit my capstone project?", books, "Electrical", "Y3", "ROLE_STUDENT");
        assertTrue(capstoneInfo.contains("Year 3") && capstoneInfo.contains("Year 4"));

        String pdfAnswer = rw.rp.huye.elibrary.utils.LibraryAssistant.answerQuery("Show me downloadable pdfs", books, "Electrical", "Y3", "ROLE_STUDENT");
        assertTrue(pdfAnswer.contains("PDF"));
    }

    @Test
    public void searchEngine_tokenizedAndFuzzyMatching_doesNotRequireExactName() {
        Book book = new Book("1", "Electrical Circuit Analysis", "J. O. Mutabazi", "Electrical", "2024", "5.4 MB", "350", "Desc", 0);

        // Partial word prefix matching
        assertTrue(rw.rp.huye.elibrary.utils.SearchEngine.matches(book, "elec"));
        assertTrue(rw.rp.huye.elibrary.utils.SearchEngine.matches(book, "circ"));
        assertTrue(rw.rp.huye.elibrary.utils.SearchEngine.matches(book, "muta"));

        // Multi-term out of order matching
        assertTrue(rw.rp.huye.elibrary.utils.SearchEngine.matches(book, "analysis circuit"));

        // Typo tolerance fuzzy matching
        assertTrue(rw.rp.huye.elibrary.utils.SearchEngine.matches(book, "circut"));

        // Auto-complete suggestion generation
        List<Book> catalog = new ArrayList<>();
        catalog.add(book);
        List<String> suggestions = rw.rp.huye.elibrary.utils.SearchEngine.generateAutoCompleteSuggestions(catalog);
        assertTrue(suggestions.contains("Electrical Circuit Analysis"));
        assertTrue(suggestions.contains("J. O. Mutabazi"));
    }
}