package fr.homestudent.model;

import java.time.LocalDateTime;

public record Announcement(long id, String title, String content, boolean published,
                           LocalDateTime publishedAt) {
}
