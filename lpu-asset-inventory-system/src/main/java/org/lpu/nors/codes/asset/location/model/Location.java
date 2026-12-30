package org.lpu.nors.codes.asset.location.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.lpu.nors.codes.asset.common.TimestampedEntity;

@Entity
@Table(name = "locations")
public class Location extends TimestampedEntity {

    @Column(nullable = false, length = 120)
    private String building;

    @Column(nullable = false, length = 80)
    private String room;

    @Column(length = 500)
    private String notes;

    @Column(nullable = false)
    private boolean active = true;

    public String getBuilding() {
        return building;
    }

    public void setBuilding(String building) {
        this.building = building;
    }

    public String getRoom() {
        return room;
    }

    public void setRoom(String room) {
        this.room = room;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String label() {
        return building + " / " + room;
    }
}
