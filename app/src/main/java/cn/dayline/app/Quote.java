package cn.dayline.app;

/** One immutable entry from the bundled, attributed quote collection. */
public final class Quote {
    public final int id;
    public final String text;
    public final String source;
    public final String author;
    public final String category;

    public Quote(int id, String text, String source, String author, String category) {
        this.id = id;
        this.text = text == null ? "" : text;
        this.source = source == null ? "" : source;
        this.author = author == null ? "" : author;
        this.category = category == null ? "" : category;
    }
}
