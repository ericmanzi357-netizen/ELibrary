package rw.rp.huye.elibrary.api;

import rw.rp.huye.elibrary.R;
import rw.rp.huye.elibrary.models.Book;

public class BookResponse {
    private Long id;
    private String title;
    private String author;
    private Category category;
    private String publicationYear;
    private Integer pages;
    private String description;
    private String accessPermission;
    private String coverImageUrl;
    private String approvalStatus;
    private Boolean hasPdf;
    private String pdfFileSize;

    public Book toBook() {
        return new Book(
                id == null ? "" : String.valueOf(id),
                title == null ? "Untitled" : title,
                author == null ? "Unknown Author" : author,
                getCategoryName(),
                publicationYear == null ? "" : publicationYear,
                "",
                pages == null ? "" : String.valueOf(pages),
                description == null ? "" : description,
                R.drawable.ic_rp_logo,
                Boolean.TRUE.equals(hasPdf),
                pdfFileSize == null ? "" : pdfFileSize,
                accessPermission == null ? "" : accessPermission,
                coverImageUrl
        );
    }

    public Long getId() { return id; }
    public String getTitle() { return title == null ? "" : title; }
    public String getAuthor() { return author == null ? "" : author; }
    public String getCategoryName() {
        if (category == null) return "";
        return category.name == null ? "" : category.name;
    }
    public String getPublicationYear() { return publicationYear == null ? "" : publicationYear; }
    public Integer getPages() { return pages; }
    public String getDescription() { return description == null ? "" : description; }
    public String getAccessPermission() { return accessPermission == null ? "" : accessPermission; }
    public String getCoverImageUrl() { return coverImageUrl; }
    public String getApprovalStatus() { return approvalStatus; }
    public Boolean getHasPdf() { return Boolean.TRUE.equals(hasPdf); }
    public String getPdfFileSize() { return pdfFileSize == null ? "" : pdfFileSize; }

    public static class Category {
        private String name;
        public String getName() { return name == null ? "" : name; }
    }
}
