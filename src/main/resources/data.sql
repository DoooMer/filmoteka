CREATE TABLE IF NOT EXISTS films
(
    id            INT AUTO_INCREMENT PRIMARY KEY,
    title         VARCHAR(255) NOT NULL,
    title_origin  VARCHAR(255),
    release_year  INT,
    genre         VARCHAR(255),
    director      VARCHAR(255),
    actors        CLOB,
    cover_image_url VARCHAR(255),
    created_at    TIMESTAMP NOT NULL,
    updated_at    TIMESTAMP NOT NULL,
    deleted_at    TIMESTAMP
);

CREATE TABLE IF NOT EXISTS film_disks
(
    id         INT AUTO_INCREMENT PRIMARY KEY,
    film_id    INT NOT NULL,
    number     INT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    FOREIGN KEY (film_id) REFERENCES films (id) ON UPDATE CASCADE ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS film_disks_number ON film_disks (number);

CREATE TABLE IF NOT EXISTS film_links
(
    id         INT AUTO_INCREMENT PRIMARY KEY,
    film_id    INT NOT NULL,
    link       VARCHAR(255) NOT NULL,
    title      VARCHAR(255),
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    FOREIGN KEY (film_id) REFERENCES films (id) ON UPDATE CASCADE ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS disk_rents
(
    id          INT AUTO_INCREMENT PRIMARY KEY,
    disk_number INT NOT NULL,
    whom        VARCHAR(255) NOT NULL,
    created_at  TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS playlists
(
    id         INT AUTO_INCREMENT PRIMARY KEY,
    title      VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    deleted_at TIMESTAMP
);

CREATE TABLE IF NOT EXISTS playlist_films
(
    id          INT AUTO_INCREMENT PRIMARY KEY,
    playlist_id INT NOT NULL,
    film_id     INT NOT NULL,
    FOREIGN KEY (playlist_id) REFERENCES playlists (id) ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (film_id) REFERENCES films (id) ON UPDATE CASCADE ON DELETE CASCADE
);
