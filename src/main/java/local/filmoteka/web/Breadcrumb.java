package local.filmoteka.web;

public record Breadcrumb(String title, String url) {
    public Breadcrumb(String title) {
        this(title, null);
    }
}
