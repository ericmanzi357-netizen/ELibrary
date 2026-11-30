package rw.rp.huye.elibrary;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import rw.rp.huye.elibrary.models.Book;
import rw.rp.huye.elibrary.utils.LibraryAssistant;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class LibraryAssistantUnitTest {

    @Test
    public void commonLibraryQuestions_getShortHelpfulAnswers() {
        String borrowing = LibraryAssistant.answerCommonQuestion("How do I borrow a book?");
        assertNotNull(borrowing);
        assertTrue(borrowing.contains("disabled") || borrowing.contains("digital"));

        String returning = LibraryAssistant.answerCommonQuestion("How do I return a book?");
        assertNotNull(returning);
        assertTrue(returning.contains("disabled") || returning.contains("digital"));

        assertNull(LibraryAssistant.answerCommonQuestion("Show me books about solar energy"));
        assertNull(LibraryAssistant.answerCommonQuestion("Which books are about solar energy?"));
    }

    @Test
    public void unknownLibraryDetails_areNotInvented() {
        String answer = LibraryAssistant.answerCommonQuestion("What time does the library open?");
        assertNotNull(answer);
        assertTrue(answer.contains("don't have confirmed"));
    }

    @Test
    public void catalogQuestion_matchesSubjectAndReturnsAtMostThreeBooks() {
        List<Book> books = Arrays.asList(
                book("1", "Solar Energy Systems", "A. Mutabazi", "Energy"),
                book("2", "Electrical Circuit Analysis", "J. Nkurunziza", "Electrical"),
                book("3", "Solar Power Design", "B. Uwase", "Energy"),
                book("4", "Renewable Energy Storage", "C. Mugisha", "Energy")
        );

        String answer = LibraryAssistant.answerCatalogQuestion("Do you have books about solar energy?", books);

        assertTrue(answer.contains("Solar Energy Systems"));
        assertTrue(answer.contains("Solar Power Design"));
        assertFalse(answer.contains("Electrical Circuit Analysis"));
        assertTrue(answer.contains("Renewable Energy Storage"));
        assertTrue(answer.split("\n").length <= 4);
    }

    @Test
    public void generalCatalogQuestion_returnsShortList() {
        List<Book> books = Arrays.asList(
                book("1", "Solar Energy", "A. Mutabazi", "Energy"),
                book("2", "Circuit Analysis", "J. Nkurunziza", "Electrical"),
                book("3", "Applied Mathematics", "B. Uwase", "Mathematics"),
                book("4", "Civil Engineering", "C. Mugisha", "Civil")
        );

        String answer = LibraryAssistant.answerCatalogQuestion("What books do you have?", books);

        assertTrue(answer.contains("Solar Energy"));
        assertTrue(answer.contains("Applied Mathematics"));
        assertFalse(answer.contains("Civil Engineering"));
    }

    private Book book(String id, String title, String author, String category) {
        return new Book(id, title, author, category, "2025", "", "", "", 0);
    }
}
