package ua.repository;

import ua.library.*;
import ua.enums.BookStatus;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Logger;
import java.util.logging.Level;
import java.util.stream.Collectors;

public class ComparisonDemo {
    
    private static final Logger logger = Logger.getLogger(ComparisonDemo.class.getName());
    
    public static class ComparisonResult {
        private final String approach;
        private final long result;
        private final long executionTime;
        
        public ComparisonResult(String approach, long result, long executionTime) {
            this.approach = approach;
            this.result = result;
            this.executionTime = executionTime;
        }
        
        public String getApproach() { return approach; }
        public long getResult() { return result; }
        public long getExecutionTime() { return executionTime; }
        
        @Override
        public String toString() {
            return String.format("%s: result=%d, time=%d ms", approach, result, executionTime);
        }
    }
    
    public static ComparisonResult filterWithParallelStream(BookRepository repo, BookStatus status) {
        logger.log(Level.INFO, "Starting filter operation with parallelStream");
        long startTime = System.currentTimeMillis();
        
        long count = repo.getAll().parallelStream()
            .filter(book -> book.getStatus() == status)
            .count();
        
        long endTime = System.currentTimeMillis();
        long executionTime = endTime - startTime;
        
        logger.log(Level.INFO, "parallelStream completed: count={0}, time={1} ms", 
                  new Object[]{count, executionTime});
        
        return new ComparisonResult("parallelStream", count, executionTime);
    }
    
    public static ComparisonResult filterWithExecutorService(BookRepository repo, BookStatus status, 
                                                             ExecutorService executor) {
        logger.log(Level.INFO, "Starting filter operation with ExecutorService");
        long startTime = System.currentTimeMillis();
        
        List<Book> books = repo.getAll();
        int chunkSize = Math.max(1, books.size() / Runtime.getRuntime().availableProcessors());
        List<Future<Long>> futures = new ArrayList<>();
        
        for (int i = 0; i < books.size(); i += chunkSize) {
            final int start = i;
            final int end = Math.min(i + chunkSize, books.size());
            List<Book> chunk = books.subList(start, end);
            
            Future<Long> future = executor.submit(() -> {
                String threadName = Thread.currentThread().getName();
                logger.log(Level.INFO, "Thread {0} processing chunk [{1}-{2}]", 
                          new Object[]{threadName, start, end});
                return chunk.stream()
                    .filter(book -> book.getStatus() == status)
                    .count();
            });
            futures.add(future);
        }
        
        long count = 0;
        try {
            for (Future<Long> future : futures) {
                count += future.get();
            }
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error in ExecutorService filter: {0}", e.getMessage());
        }
        
        long endTime = System.currentTimeMillis();
        long executionTime = endTime - startTime;
        
        logger.log(Level.INFO, "ExecutorService completed: count={0}, time={1} ms", 
                  new Object[]{count, executionTime});
        
        return new ComparisonResult("ExecutorService", count, executionTime);
    }
    
    public static ComparisonResult filterWithCompletableFuture(BookRepository repo, BookStatus status, 
                                                               ExecutorService executor) {
        logger.log(Level.INFO, "Starting filter operation with CompletableFuture");
        long startTime = System.currentTimeMillis();
        
        List<Book> books = repo.getAll();
        int chunkSize = Math.max(1, books.size() / Runtime.getRuntime().availableProcessors());
        List<CompletableFuture<Long>> futures = new ArrayList<>();
        
        for (int i = 0; i < books.size(); i += chunkSize) {
            final int start = i;
            final int end = Math.min(i + chunkSize, books.size());
            List<Book> chunk = books.subList(start, end);
            
            CompletableFuture<Long> future = CompletableFuture.supplyAsync(() -> {
                String threadName = Thread.currentThread().getName();
                logger.log(Level.INFO, "Thread {0} processing chunk [{1}-{2}]", 
                          new Object[]{threadName, start, end});
                return chunk.stream()
                    .filter(book -> book.getStatus() == status)
                    .count();
            }, executor);
            futures.add(future);
        }
        
        long count = 0;
        try {
            CompletableFuture<Void> allFutures = CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0]));
            count = allFutures.thenApply(v -> 
                futures.stream()
                    .mapToLong(f -> {
                        try {
                            return f.get();
                        } catch (Exception e) {
                            logger.log(Level.SEVERE, "Error getting CompletableFuture result: {0}", 
                                      e.getMessage());
                            return 0L;
                        }
                    })
                    .sum()
            ).get();
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error in CompletableFuture filter: {0}", e.getMessage());
        }
        
        long endTime = System.currentTimeMillis();
        long executionTime = endTime - startTime;
        
        logger.log(Level.INFO, "CompletableFuture completed: count={0}, time={1} ms", 
                  new Object[]{count, executionTime});
        
        return new ComparisonResult("CompletableFuture", count, executionTime);
    }
    
    public static ComparisonResult countWithParallelStream(ReaderRepository repo, String firstName) {
        logger.log(Level.INFO, "Starting count operation with parallelStream");
        long startTime = System.currentTimeMillis();
        
        long count = repo.getAll().parallelStream()
            .filter(reader -> reader.firstName().equalsIgnoreCase(firstName))
            .count();
        
        long endTime = System.currentTimeMillis();
        long executionTime = endTime - startTime;
        
        logger.log(Level.INFO, "parallelStream count completed: count={0}, time={1} ms", 
                  new Object[]{count, executionTime});
        
        return new ComparisonResult("parallelStream", count, executionTime);
    }
    
    public static ComparisonResult countWithCompletableFuture(ReaderRepository repo, String firstName, 
                                                             ExecutorService executor) {
        logger.log(Level.INFO, "Starting count operation with CompletableFuture");
        long startTime = System.currentTimeMillis();
        
        List<Reader> readers = repo.getAll();
        int chunkSize = Math.max(1, readers.size() / Runtime.getRuntime().availableProcessors());
        List<CompletableFuture<Long>> futures = new ArrayList<>();
        
        for (int i = 0; i < readers.size(); i += chunkSize) {
            final int start = i;
            final int end = Math.min(i + chunkSize, readers.size());
            List<Reader> chunk = readers.subList(start, end);
            
            CompletableFuture<Long> future = CompletableFuture.supplyAsync(() -> {
                String threadName = Thread.currentThread().getName();
                logger.log(Level.INFO, "Thread {0} processing chunk [{1}-{2}]", 
                          new Object[]{threadName, start, end});
                return chunk.stream()
                    .filter(reader -> reader.firstName().equalsIgnoreCase(firstName))
                    .count();
            }, executor);
            futures.add(future);
        }
        
        long count = 0;
        try {
            CompletableFuture<Void> allFutures = CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0]));
            count = allFutures.thenApply(v -> 
                futures.stream()
                    .mapToLong(f -> {
                        try {
                            return f.get();
                        } catch (Exception e) {
                            logger.log(Level.SEVERE, "Error getting CompletableFuture result: {0}", 
                                      e.getMessage());
                            return 0L;
                        }
                    })
                    .sum()
            ).get();
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Error in CompletableFuture count: {0}", e.getMessage());
        }
        
        long endTime = System.currentTimeMillis();
        long executionTime = endTime - startTime;
        
        logger.log(Level.INFO, "CompletableFuture count completed: count={0}, time={1} ms", 
                  new Object[]{count, executionTime});
        
        return new ComparisonResult("CompletableFuture", count, executionTime);
    }
    
    public static void compareFiltering(BookRepository repo, BookStatus status) {
        logger.log(Level.INFO, "=== Comparing filtering approaches ===");
        
        ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        
        ComparisonResult parallelStreamResult = filterWithParallelStream(repo, status);
        ComparisonResult executorServiceResult = filterWithExecutorService(repo, status, executor);
        ComparisonResult completableFutureResult = filterWithCompletableFuture(repo, status, executor);
        
        logger.log(Level.INFO, "=== Comparison Results ===");
        logger.log(Level.INFO, parallelStreamResult.toString());
        logger.log(Level.INFO, executorServiceResult.toString());
        logger.log(Level.INFO, completableFutureResult.toString());
        
        executor.shutdown();
        try {
            if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
    
    public static void compareCounting(ReaderRepository repo, String firstName) {
        logger.log(Level.INFO, "=== Comparing counting approaches ===");
        
        ExecutorService executor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
        
        ComparisonResult parallelStreamResult = countWithParallelStream(repo, firstName);
        ComparisonResult completableFutureResult = countWithCompletableFuture(repo, firstName, executor);
        
        logger.log(Level.INFO, "=== Comparison Results ===");
        logger.log(Level.INFO, parallelStreamResult.toString());
        logger.log(Level.INFO, completableFutureResult.toString());
        
        executor.shutdown();
        try {
            if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}

