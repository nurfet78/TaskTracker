package org.nurfet.tasktracker.repository.spec;

import org.nurfet.tasktracker.domain.entity.Task;
import org.nurfet.tasktracker.domain.enums.TaskPriority;
import org.nurfet.tasktracker.domain.enums.TaskStatus;
import org.springframework.data.jpa.domain.Specification;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class TaskSpecifications {

    private TaskSpecifications() {}

    private static String escape(String s) {
        return s.replace("\\", "\\\\")
                .replace("%", "\\%").replace("_", "\\_");
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        return (root, query, cb) -> status == null
                ? cb.conjunction()
                : cb.equal(root.get("status"), status);
    }

    public static Specification<Task> hasPriority(TaskPriority priority) {
        return (root, query, cb) -> priority == null
                ? cb.conjunction()
                : cb.equal(root.get("priority"), priority);
    }

    public static Specification<Task> titleContains(String q) {
        return (root, query, cb) -> {
            if (q == null || q.isBlank()) {
                return cb.conjunction();
            }
            String pattern = "%" + escape(q.strip().toLowerCase(Locale.ROOT)) + "%";
            return cb.like(cb.lower(root.get("title")), pattern, '\\');
        };
    }

    public static Specification<Task> isActive(Boolean active) {
        return (root, query, cb) -> {
            if (active == null) {
                return cb.conjunction();
            }

            List<TaskStatus> statuses = Arrays.stream(TaskStatus.values())
                    .filter(status -> status.isActive() == active)
                    .toList();

            return root.get("status").in(statuses);
        };
    }

    public static Specification<Task> byFilter(TaskFilter filter) {
        return Specification.allOf(
                hasStatus(filter.status()),
                hasPriority(filter.priority()),
                titleContains(filter.q()),
                isActive(filter.active()));
    }
}
