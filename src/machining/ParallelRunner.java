package machining;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.IntFunction;

public final class ParallelRunner {
    private static int threads = Runtime.getRuntime().availableProcessors();

    private ParallelRunner() {
    }

    public static void setThreads(int n) {
        threads = Math.max(1, n);
    }

    public static int getThreads() {
        return threads;
    }

    public static <T> List<T> map(int n, IntFunction<T> task) {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<T>> futures = new ArrayList<>(n);
            for (int i = 0; i < n; i++) {
                final int index = i;
                futures.add(pool.submit(() -> task.apply(index)));
            }
            List<T> results = new ArrayList<>(n);
            for (Future<T> f : futures) {
                results.add(f.get());
            }
            return results;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Виконання прогонів перервано", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("Помилка під час прогону моделі", e.getCause());
        } finally {
            pool.shutdown();
        }
    }
}
