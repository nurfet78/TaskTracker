package org.nurfet.tasktracker.domain.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import org.nurfet.tasktracker.domain.enums.TaskPriority;
import org.nurfet.tasktracker.domain.enums.TaskStatus;
import org.nurfet.tasktracker.exception.InvalidStatusTransitionException;
import org.nurfet.tasktracker.util.Validate;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.Instant;
import java.util.Objects;

@Entity
@Table(name = "tasks")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Getter
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'NEW'")
    @Column(name = "status", nullable = false, length = 20)
    private TaskStatus status;

    @Enumerated(EnumType.STRING)
    @ColumnDefault("'MEDIUM'")
    @NotNull
    @Column(name = "priority", nullable = false, length = 20)
    private TaskPriority priority;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    public Task(String title, String description, TaskPriority priority) {
        this.title = Validate.notBlank(title, "title", 200);
        this.description = description;
        this.status = TaskStatus.NEW;
        this.priority = Objects.requireNonNullElse(priority, TaskPriority.MEDIUM);
    }

    public void update(String title, String description, TaskPriority priority) {
        this.title = Validate.notBlank(title, "title", 200);
        this.description = description;
        this.priority = priority;
    }

    public void transitionTo(TaskStatus newStatus, Instant now) {
        if (!status.canTransitionTo(newStatus)) {
            throw InvalidStatusTransitionException.of(status, newStatus);
        }

        status = newStatus;
        if (newStatus == TaskStatus.DONE) {
            completedAt = now;
        }
    }
}
