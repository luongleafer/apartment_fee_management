CREATE TABLE user_account (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(100) UNIQUE,
    phone VARCHAR(15),
    role VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    must_change_password BOOLEAN NOT NULL,
    created_by BIGINT NULL,
    created_at DATETIME NOT NULL,
    last_login_at DATETIME NULL,
    CONSTRAINT fk_user_account_created_by FOREIGN KEY (created_by) REFERENCES user_account (id)
);
