-- Tables V1 de ServeurEncodage/CreationBD.cpp, sans les données de travail.
CREATE TABLE authors (
    id INT(4) AUTO_INCREMENT PRIMARY KEY,
    last_name VARCHAR(20),
    first_name VARCHAR(20),
    birth_date DATE
);

CREATE TABLE subjects (
    id INT(4) AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(20)
);

CREATE TABLE books (
    id INT(4) AUTO_INCREMENT PRIMARY KEY,
    author_id INT,
    subject_id INT,
    title VARCHAR(100),
    isbn VARCHAR(20),
    page_count INT,
    stock_quantity INT,
    price DECIMAL(10, 2),
    publish_year INT,
    FOREIGN KEY (author_id) REFERENCES authors(id),
    FOREIGN KEY (subject_id) REFERENCES subjects(id)
);

CREATE TABLE employees (
    id INT(4) AUTO_INCREMENT PRIMARY KEY,
    login VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL
);

CREATE TABLE clients (
    id INT(4) AUTO_INCREMENT PRIMARY KEY,
    last_name VARCHAR(20),
    first_name VARCHAR(20),
    address VARCHAR(255)
);

CREATE TABLE caddies (
    id INT(4) AUTO_INCREMENT PRIMARY KEY,
    clientId INT,
    date DATE,
    amount DECIMAL(10, 2),
    payed BOOLEAN,
    FOREIGN KEY (clientId) REFERENCES clients(id)
);

CREATE TABLE caddy_items (
    id INT(4) AUTO_INCREMENT PRIMARY KEY,
    caddyId INT,
    bookId INT,
    quantity INT,
    FOREIGN KEY (caddyId) REFERENCES caddies(id),
    FOREIGN KEY (bookId) REFERENCES books(id)
);
