package com.tvplayerbg.app.util;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public final class Async {
    private static final ExecutorService IO = Executors.newFixedThreadPool(4);
    private static final ExecutorService SINGLE = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Async() {
    }

    public static void io(Runnable task) {
        IO.execute(task);
    }

    public static Future<?> ioFuture(Runnable task) {
        return IO.submit(task);
    }

    public static void single(Runnable task) {
        SINGLE.execute(task);
    }

    public static void ui(Runnable task) {
        MAIN.post(task);
    }

    public static void uiDelayed(Runnable task, long delayMs) {
        MAIN.postDelayed(task, delayMs);
    }

    public static void uiRemove(Runnable task) {
        MAIN.removeCallbacks(task);
    }

    public static ExecutorService ioPool() {
        return IO;
    }

    public static Handler main() {
        return MAIN;
    }
}
