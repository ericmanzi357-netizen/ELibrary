package rw.rp.huye.elibrary.models;

public class NotificationItem {
    private final String id;
    private final String title;
    private final String message;
    private final String date;
    private final String type;
    private final String coverUrl;
    private final Book relatedBook;

    public NotificationItem(String id, String title, String message, String date, String type, String coverUrl, Book relatedBook) {
        this.id = id;
        this.title = title;
        this.message = message;
        this.date = date;
        this.type = type;
        this.coverUrl = coverUrl;
        this.relatedBook = relatedBook;
    }

    public String getId() { return id; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public String getDate() { return date == null ? "" : date; }
    public String getType() { return type; }
    public String getCoverUrl() { return coverUrl; }
    public Book getRelatedBook() { return relatedBook; }
}