package com.example.smartfooddeliverysystem.presentation.util;

import javafx.concurrent.Task;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Executes database work off the JavaFX thread; callbacks run on the JavaFX thread. */
public final class UiTasks {
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "driver-ui-worker");
        thread.setDaemon(true);
        return thread;
    });
    private UiTasks() { }
    public static <T> void run(Callable<T> work, Consumer<T> success, Consumer<Throwable> failure) {
        Task<T> task = new Task<>() {
            @Override protected T call() throws Exception { return work.call(); }
        };
        task.setOnSucceeded(event -> success.accept(task.getValue()));
        task.setOnFailed(event -> failure.accept(task.getException()));
        EXECUTOR.execute(task);
    }
}
