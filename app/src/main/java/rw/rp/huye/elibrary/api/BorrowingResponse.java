package rw.rp.huye.elibrary.api;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.models.Book;

public class BorrowingResponse {
    private Long id;
    private String status;
    private String borrowType;
    private String qrCodeData;
    private String requestDate;
    private String approvalDate;
    private String collectionDate;
    private String dueDate;
    private String returnDate;
    private User user;
    private BookItem book;

    public Long getId() { return id; }
    public String getStatus() { return status; }
    public String getQrCodeData() { return qrCodeData == null ? "" : qrCodeData; }
    public String getRequestDate() { return requestDate == null ? "" : requestDate; }
    public String getApprovalDate() { return approvalDate == null ? "" : approvalDate; }
    public String getCollectionDate() { return collectionDate == null ? "" : collectionDate; }
    public String getDueDate() { return dueDate == null ? "" : dueDate; }
    public String getReturnDate() { return returnDate == null ? "" : returnDate; }

    public String getRelevantDate() {
        if ("RETURNED".equalsIgnoreCase(status) && returnDate != null && !returnDate.isEmpty()) {
            return returnDate;
        }
        if ("COLLECTED".equalsIgnoreCase(status) && collectionDate != null && !collectionDate.isEmpty()) {
            return collectionDate;
        }
        if ("APPROVED".equalsIgnoreCase(status) && approvalDate != null && !approvalDate.isEmpty()) {
            return approvalDate;
        }
        return requestDate == null ? "" : requestDate;
    }

    public String getBookTitle() { return book == null ? "" : (book.title == null ? "" : book.title); }
    public String getBookCoverUrl() { return book == null ? null : book.coverImageUrl; }
    public String getBorrowerName() {
        return user == null ? "" : user.fullName + " (" + user.studentId + ")";
    }

    public Book toBook() {
        if (book == null) return null;
        return new Book(
                book.id == null ? "" : String.valueOf(book.id),
                book.title == null ? "Untitled" : book.title,
                book.author == null ? "Unknown Author" : book.author,
                book.category == null ? "" : (book.category.name == null ? "" : book.category.name),
                book.publicationYear == null ? "" : book.publicationYear,
                "",
                book.pages == null ? "" : String.valueOf(book.pages),
                book.description == null ? "" : book.description,
                R.drawable.ic_rp_logo,
                Boolean.TRUE.equals(book.hasPdf),
                book.pdfFileSize == null ? "" : book.pdfFileSize,
                book.accessPermission == null ? "" : book.accessPermission,
                book.coverImageUrl
        );
    }

    private static class User {
        private String fullName;
        private String studentId;
    }

    private static class BookItem {
        private Long id;
        private String title;
        private String author;
        private Category category;
        private String publicationYear;
        private Integer pages;
        private String description;
        private String accessPermission;
        private String coverImageUrl;
        private Boolean hasPdf;
        private String pdfFileSize;
    }

    private static class Category {
        private String name;
    }
}