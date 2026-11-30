package rw.rp.huye.elibrary.models;

import java.io.Serializable;
import java.util.Locale;

public class Book implements Serializable {
    private final String id;
    private final String title;
    private final String author;
    private final String category;
    private final String publicationYear;
    private final String fileSize;
    private final String pages;
    private final String description;
    private final int coverDrawableRes;
    private final String coverImageUrl;
    private final boolean hasPdf;
    private final String pdfFileSize;
    private final String accessPermission;
    private boolean isBookmarked;

    public Book(String id, String title, String author, String category, String publicationYear,
                String fileSize, String pages, String description, int coverDrawableRes) {
        this(id, title, author, category, publicationYear, fileSize, pages, description,
                coverDrawableRes, false, null, null, null);
    }

    public Book(String id, String title, String author, String category, String publicationYear,
                String fileSize, String pages, String description, int coverDrawableRes,
                boolean hasPdf, String pdfFileSize, String accessPermission) {
        this(id, title, author, category, publicationYear, fileSize, pages, description,
                coverDrawableRes, hasPdf, pdfFileSize, accessPermission, null);
    }

    public Book(String id, String title, String author, String category, String publicationYear,
                String fileSize, String pages, String description, int coverDrawableRes,
                boolean hasPdf, String pdfFileSize, String accessPermission, String coverImageUrl) {
        this.id = id;
        this.title = title;
        this.author = author;
        this.category = category;
        this.publicationYear = publicationYear;
        this.fileSize = fileSize;
        this.pages = pages;
        this.description = description;
        this.coverDrawableRes = coverDrawableRes;
        this.coverImageUrl = coverImageUrl;
        this.hasPdf = hasPdf;
        this.pdfFileSize = pdfFileSize;
        this.accessPermission = accessPermission;
        this.isBookmarked = false;
    }

    public String getId() {
        return id == null ? "" : id;
    }

    public String getTitle() {
        return title == null ? "" : title;
    }

    public String getAuthor() {
        return author == null ? "" : author;
    }

    public String getCategory() {
        return category == null ? "" : category;
    }

    public String getPublicationYear() {
        return publicationYear == null ? "" : publicationYear;
    }

    public String getFileSize() {
        if (fileSize != null && !fileSize.isEmpty()) return fileSize;
        if (pdfFileSize == null || pdfFileSize.isEmpty()) return "";
        try {
            long bytes = Long.parseLong(pdfFileSize);
            return bytes >= 1024L * 1024L
                    ? String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
                    : String.format(Locale.getDefault(), "%d KB", bytes / 1024L);
        } catch (NumberFormatException ignored) {
            return pdfFileSize;
        }
    }

    public String getPages() {
        return pages == null ? "" : pages;
    }

    public String getDescription() {
        return description == null ? "" : description;
    }

    public int getCoverDrawableRes() {
        return coverDrawableRes;
    }

    public String getCoverImageUrl() {
        return coverImageUrl;
    }

    public boolean hasPdf() {
        return hasPdf;
    }

    public String getPdfFileSize() {
        return pdfFileSize == null ? "" : pdfFileSize;
    }

    public String getAccessPermission() {
        return accessPermission == null ? "" : accessPermission;
    }

    public boolean isBookmarked() {
        return isBookmarked;
    }

    public void setBookmarked(boolean bookmarked) {
        isBookmarked = bookmarked;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Book book = (Book) o;
        return getId().equals(book.getId());
    }

    @Override
    public int hashCode() {
        return getId().hashCode();
    }
}