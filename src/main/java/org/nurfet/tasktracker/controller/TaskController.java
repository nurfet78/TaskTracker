package org.nurfet.tasktracker.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.nurfet.tasktracker.domain.enums.TaskPriority;
import org.nurfet.tasktracker.domain.enums.TaskStatus;
import org.nurfet.tasktracker.dto.request.ChangeStatusRequest;
import org.nurfet.tasktracker.dto.request.CreateTaskRequest;
import org.nurfet.tasktracker.dto.request.UpdateTaskRequest;
import org.nurfet.tasktracker.dto.response.PageResponse;
import org.nurfet.tasktracker.dto.response.TaskResponse;
import org.nurfet.tasktracker.repository.spec.TaskFilter;
import org.nurfet.tasktracker.service.TaskService;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springdoc.core.annotations.ParameterObject;

@RestController
@RequestMapping("/api/v1/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService taskService;

    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody CreateTaskRequest request) {
        TaskResponse response = taskService.create(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PutMapping("/{id}")
    public ResponseEntity<TaskResponse> update(@PathVariable Long id,
                                               @Valid @RequestBody UpdateTaskRequest request) {

        return ResponseEntity.ok(taskService.update(id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<TaskResponse> changeStatus(@PathVariable Long id,
                                                     @Valid @RequestBody ChangeStatusRequest request) {

        return ResponseEntity.ok(taskService.changeStatus(id, request));
    }

    @GetMapping("/{id}")
    public ResponseEntity<TaskResponse> getById(@PathVariable Long id) {
        return ResponseEntity.ok(taskService.findById(id));
    }

    @GetMapping
    public ResponseEntity<PageResponse<TaskResponse>> getAll(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false)TaskPriority priority,
            @RequestParam(required = false) @Size(max = 200) String q,
            @ParameterObject @PageableDefault(size = 20, sort = {"createdAt", "id"},
            direction = Sort.Direction.DESC) Pageable pageable) {

        TaskFilter filter = new TaskFilter(active, status, priority, q);
        return ResponseEntity.ok(taskService.getAll(filter, pageable));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
