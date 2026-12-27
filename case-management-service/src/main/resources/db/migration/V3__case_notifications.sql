CREATE TABLE case_notifications (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    recipient_id VARCHAR(40) NOT NULL,
    case_id VARCHAR(40) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    read_at TIMESTAMP(6),
    INDEX idx_notifications_recipient (recipient_id, id)
);
