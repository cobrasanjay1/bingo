CREATE TABLE IF NOT EXISTS rooms (
    id VARCHAR(36) PRIMARY KEY,
    code VARCHAR(5) UNIQUE NOT NULL,
    host_player_id VARCHAR(36) NOT NULL,
    status VARCHAR(20) NOT NULL,
    include_diagonals BOOLEAN NOT NULL DEFAULT TRUE,
    tie_mode VARCHAR(20) NOT NULL DEFAULT 'ALLOW_CO_WINNERS',
    current_turn_player_id VARCHAR(36),
    turn_deadline TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE IF NOT EXISTS players (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    session_user_id VARCHAR(100) NOT NULL,
    join_order INT NOT NULL,
    status VARCHAR(20) NOT NULL,
    disconnected_at TIMESTAMP,
    card TEXT,
    card_locked BOOLEAN NOT NULL DEFAULT FALSE,
    marked_numbers TEXT NOT NULL DEFAULT '[]',
    completed_lines TEXT NOT NULL DEFAULT '[]',
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS calls (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    number INT NOT NULL,
    caller_player_id VARCHAR(36),
    sequence INT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE,
    CONSTRAINT unique_room_number UNIQUE (room_id, number),
    CONSTRAINT unique_room_sequence UNIQUE (room_id, sequence)
);

CREATE TABLE IF NOT EXISTS room_events (
    id VARCHAR(36) PRIMARY KEY,
    room_id VARCHAR(36) NOT NULL,
    sequence INT NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL,
    FOREIGN KEY (room_id) REFERENCES rooms(id) ON DELETE CASCADE,
    CONSTRAINT unique_room_event_sequence UNIQUE (room_id, sequence)
);
