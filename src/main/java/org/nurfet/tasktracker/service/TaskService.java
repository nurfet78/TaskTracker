package org.nurfet.tasktracker.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.nurfet.tasktracker.domain.entity.Task;
import org.nurfet.tasktracker.domain.enums.TaskStatus;
import org.nurfet.tasktracker.dto.request.ChangeStatusRequest;
import org.nurfet.tasktracker.dto.request.CreateTaskRequest;
import org.nurfet.tasktracker.dto.request.UpdateTaskRequest;
import org.nurfet.tasktracker.dto.response.PageResponse;
import org.nurfet.tasktracker.dto.response.TaskResponse;
import org.nurfet.tasktracker.exception.InvalidTaskStateException;
import org.nurfet.tasktracker.exception.TaskNotEditableException;
import org.nurfet.tasktracker.exception.TaskNotFoundException;
import org.nurfet.tasktracker.mapper.TaskMapper;
import org.nurfet.tasktracker.repository.TaskRepository;
import org.nurfet.tasktracker.repository.spec.TaskFilter;
import org.nurfet.tasktracker.repository.spec.TaskSpecifications;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;

@Service
@Slf4j
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskMapper taskMapper;
    private final Clock clock;

    private static final Set<String> SORTABLE_FIELDS =
            Set.of("id", "title", "status", "priority", "createdAt", "updatedAt", "completedAt");

    public static void validateSort(Pageable pageable, Set<String> allowedFields) {
        for (Sort.Order order : pageable.getSort()) {
            if (!allowedFields.contains(order.getProperty())) {
                throw new IllegalArgumentException(
                        "Недопустимое поле сортировки '%s'. Допустимые поля: %s"
                                .formatted(order.getProperty(),
                                        String.join(", ", new TreeSet<>(allowedFields))));
            }
        }
    }

    public static Pageable withIdTiebreaker(Pageable pageable) {
        if (pageable.isUnpaged()
                || pageable.getSort().stream()
                .anyMatch(o -> o.getProperty().equals("id"))) {
            return pageable;
        }

        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                pageable.getSort().and(Sort.by("id")));
    }

    Task getById(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> TaskNotFoundException.task(id));
    }

    private TaskResponse changeStatusInternal(Task task, TaskStatus newStatus) {
        TaskStatus previousStatus = task.getStatus();

        task.transitionTo(newStatus, Instant.now(clock));
        taskRepository.save(task);

        log.info("Статус задачи {} изменен: {} -> {}",
                task.getId(), previousStatus, newStatus);

        return taskMapper.toResponse(task);
    }

    @Transactional
    public TaskResponse create(CreateTaskRequest request) {
        log.info("Создание задачи: {}", request.title());

        Task task = taskMapper.toEntity(request);
        task = taskRepository.save(task);

        return taskMapper.toResponse(task);
    }

    @Transactional
    public TaskResponse update(Long id, UpdateTaskRequest request) {
        log.info("Обновление задачи: {}", id);

        Task task = getById(id);

        if (!task.getStatus().isEditable()) {
            throw TaskNotEditableException.cannotEdit(id, task.getStatus());
        }

        task.update(request.title(), request.description(), request.priority());

        log.info("Задача обновлена: {}", id);

        return taskMapper.toResponse(task);
    }

    @Transactional
    public TaskResponse changeStatus(Long id, ChangeStatusRequest request) {
        log.info("Изменение статуса {} -> {}", id, request.newStatus());

        Task task = getById(id);

        return changeStatusInternal(task, request.newStatus());
    }

    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> getAll(TaskFilter filter, Pageable pageable) {
        validateSort(pageable, SORTABLE_FIELDS);
        Pageable stable = withIdTiebreaker(pageable);

        Page<Task> page = taskRepository.findAll(TaskSpecifications.byFilter(filter), stable);

        return PageResponse.of(taskMapper.toResponseList(page.getContent()), page);
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id) {
        return taskMapper.toResponse(getById(id));
    }

    @Transactional
    public void delete(Long id) {
        Task task = getById(id);

        if (!task.getStatus().isDeletable()) {
            throw InvalidTaskStateException.cannotDelete(id, task.getStatus());
        }

        taskRepository.delete(task);
        log.info("Задача {} удалена", id);
    }
}
