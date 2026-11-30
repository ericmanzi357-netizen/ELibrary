package rw.rp.huye.elibrary.api;

public class BookRequest {
    private final String title;
    private final String author;
    private final String category;
    private final String publicationYear;
    private final String pages;
    private final String fileSize;
    private final String description;
    private final String accessPermission;
    private final String targetYear;
    private final String documentType;
    private final String approvalStatus;
    private final String coverImageUrl;

    public BookRequest(String title, String author, String category, String publicationYear,
                       String pages, String fileSize, String description, String accessPermission,
                       String targetYear, String documentType, String approvalStatus) {
        this(title, author, category, publicationYear, pages, fileSize, description, accessPermission, targetYear, documentType, approvalStatus, null);
    }

    public BookRequest(String title, String author, String category, String publicationYear,
                       String pages, String fileSize, String description, String accessPermission,
                       String targetYear, String documentType, String approvalStatus,
                       String coverImageUrl) {
        this.title = title;
        this.author = author;
        this.category = category;
        this.publicationYear = publicationYear;
        this.pages = pages;
        this.fileSize = fileSize;
        this.description = description;
        this.accessPermission = accessPermission;
        this.targetYear = targetYear;
        this.documentType = documentType;
        this.approvalStatus = approvalStatus;
        this.coverImageUrl = coverImageUrl;
    }
}
