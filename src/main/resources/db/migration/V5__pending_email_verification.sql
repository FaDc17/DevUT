CREATE TABLE pending_registrations (
    email VARCHAR(254) PRIMARY KEY,
    challenge VARCHAR(36) NOT NULL UNIQUE,
    first_name VARCHAR(255) NOT NULL,
    last_name VARCHAR(255) NOT NULL,
    password_hash VARCHAR(60) NOT NULL,
    code_hash VARCHAR(60) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    sent_at TIMESTAMP WITH TIME ZONE NOT NULL,
    window_start TIMESTAMP WITH TIME ZONE NOT NULL,
    sends INTEGER NOT NULL,
    attempts INTEGER NOT NULL
);
