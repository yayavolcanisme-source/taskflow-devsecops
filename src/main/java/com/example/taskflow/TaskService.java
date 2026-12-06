package com.example.taskflow;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class TaskService {

    private final Map<Long, Task> tasks = new ConcurrentHashMap<>();
    private final AtomicLong nextId = new AtomicLong();

    public List<Task> findAll() {
        return List.copyOf(tasks.values());
    }

    public Task create(String title) {
        long id = nextId.incrementAndGet();
        Task task = new Task(id, title, false);
        tasks.put(id, task);
        return task;
    }

    public Optional<Task> markDone(Long id) {
        return Optional.ofNullable(tasks.computeIfPresent(id,
                (key, task) -> new Task(task.id(), task.title(), true)));
    }

    public void clear() {
        tasks.clear();
        nextId.set(0);
    }
}
