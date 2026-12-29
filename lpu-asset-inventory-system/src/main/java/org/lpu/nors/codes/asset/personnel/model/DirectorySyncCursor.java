package org.lpu.nors.codes.asset.personnel.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "directory_sync_cursors")
public class DirectorySyncCursor {

    @Id
    @Column(length = 40)
    private String feed;

    @Column(name = "cursor_value", columnDefinition = "TEXT")
    private String cursorValue;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    public String getFeed() {
        return feed;
    }

    public void setFeed(String feed) {
        this.feed = feed;
    }

    public String getCursorValue() {
        return cursorValue;
    }

    public void setCursorValue(String cursorValue) {
        this.cursorValue = cursorValue;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
