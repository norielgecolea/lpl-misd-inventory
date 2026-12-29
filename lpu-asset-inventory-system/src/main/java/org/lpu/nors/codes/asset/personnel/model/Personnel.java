package org.lpu.nors.codes.asset.personnel.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.lpu.nors.codes.asset.common.TimestampedEntity;
import org.lpu.nors.codes.asset.organization.model.Department;
import org.lpu.nors.codes.asset.organization.model.RecordSource;

@Entity
@Table(name = "personnel")
public class Personnel extends TimestampedEntity {

    @Column(name = "employee_no", nullable = false, length = 50)
    private String employeeNo;

    @Column(name = "source_id")
    private Long sourceId;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(name = "lpu_email", length = 255)
    private String lpuEmail;

    @Column(length = 150)
    private String position;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "department_id")
    private Department department;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecordSource source;

    @Column(name = "hr_authoritative", nullable = false)
    private boolean hrAuthoritative;

    @Column(nullable = false)
    private boolean active = true;

    @Column(nullable = false)
    private boolean deleted;

    public String getEmployeeNo() {
        return employeeNo;
    }

    public void setEmployeeNo(String employeeNo) {
        this.employeeNo = employeeNo;
    }

    public Long getSourceId() {
        return sourceId;
    }

    public void setSourceId(Long sourceId) {
        this.sourceId = sourceId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getLpuEmail() {
        return lpuEmail;
    }

    public void setLpuEmail(String lpuEmail) {
        this.lpuEmail = lpuEmail;
    }

    public String getPosition() {
        return position;
    }

    public void setPosition(String position) {
        this.position = position;
    }

    public Department getDepartment() {
        return department;
    }

    public void setDepartment(Department department) {
        this.department = department;
    }

    public RecordSource getSource() {
        return source;
    }

    public void setSource(RecordSource source) {
        this.source = source;
    }

    public boolean isHrAuthoritative() {
        return hrAuthoritative;
    }

    public void setHrAuthoritative(boolean hrAuthoritative) {
        this.hrAuthoritative = hrAuthoritative;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public boolean isDeleted() {
        return deleted;
    }

    public void setDeleted(boolean deleted) {
        this.deleted = deleted;
    }
}
