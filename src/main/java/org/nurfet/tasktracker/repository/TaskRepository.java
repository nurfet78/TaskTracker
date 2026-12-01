package org.nurfet.tasktracker.repository;

import org.nurfet.tasktracker.domain.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;


@Repository
public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    @Query("""
    select count(t)
    from Task t
    where t.status in(org.nurfet.tasktracker.domain.enums.TaskStatus.NEW,
                      org.nurfet.tasktracker.domain.enums.TaskStatus.NEW)
""")
    long countActiveTasks();
}
