package ua.repository;

import ua.library.*;
import ua.enums.BookStatus;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Logger;
import java.util.logging.Level;
import java.util.stream.Collectors;

public class DataProcessor {
    
    private static final Logger logger = Logger.getLogger(DataProcessor.class.getName());
    private final ExecutorService executor;
    
    public DataProcessor(int threadPoolSize) {
        this.executor = Executors.newFixedThreadPool(threadPoolSize);
        logger.log(Level.INFO, "DataProcessor initialized with thread pool size: {0}", threadPoolSize);
    }
    
    public static class ProcessingResult {
        private final String taskName;
        private final long count;
        private final long executionTime;
        private final String threadName;
        
        public ProcessingResult(String taskName, long count, long executionTime, String threadName) {
            this.taskName = taskName;
            this.count = count;
            this.executionTime = executionTime;
            this.threadName = threadName;
        }
        
        public String getTaskName() { return taskName; }
        public long getCount() { return count; }
        public long getExecutionTime() { return executionTime; }
        public String getThreadName() { return threadName; }
        
        @Override
        public String toString() {
            return String.format("%s: count=%d, time=%d ms, thread=%s", 
                               taskName, count, executionTime, threadName);
        }
    }
    
    public CompletableFuture<ProcessingResult> filterBooksByStatus(BookRepository repo, BookStatus status) {
        return CompletableFuture.supplyAsync(() -> {
            String threadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started filtering books by status: {1}", 
                      new Object[]{threadName, status});
            long startTime = System.currentTimeMillis();
            
            try {
                long count = repo.getAll().stream()
                    .filter(book -> book.getStatus() == status)
                    .count();
                
                long endTime = System.currentTimeMillis();
                logger.log(Level.INFO, "Thread {0} finished filtering. Found {1} books in {2} ms", 
                          new Object[]{threadName, count, (endTime - startTime)});
                
                return new ProcessingResult("FilterBooksByStatus(" + status + ")", count, 
                                         endTime - startTime, threadName);
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Thread {0} error filtering books: {1}", 
                          new Object[]{threadName, e.getMessage()});
                return new ProcessingResult("FilterBooksByStatus(" + status + ")", 0, 0, threadName);
            }
        }, executor);
    }
    
    public CompletableFuture<ProcessingResult> countReadersByFirstName(ReaderRepository repo, String firstName) {
        return CompletableFuture.supplyAsync(() -> {
            String threadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started counting readers by first name: {1}", 
                      new Object[]{threadName, firstName});
            long startTime = System.currentTimeMillis();
            
            try {
                long count = repo.countByFirstName(firstName);
                
                long endTime = System.currentTimeMillis();
                logger.log(Level.INFO, "Thread {0} finished counting. Found {1} readers in {2} ms", 
                          new Object[]{threadName, count, (endTime - startTime)});
                
                return new ProcessingResult("CountReadersByFirstName(" + firstName + ")", count, 
                                         endTime - startTime, threadName);
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Thread {0} error counting readers: {1}", 
                          new Object[]{threadName, e.getMessage()});
                return new ProcessingResult("CountReadersByFirstName(" + firstName + ")", 0, 0, threadName);
            }
        }, executor);
    }
    
    public CompletableFuture<ProcessingResult> findAuthorsByBirthYearRange(AuthorRepository repo, int minYear, int maxYear) {
        return CompletableFuture.supplyAsync(() -> {
            String threadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started finding authors by birth year range: {1}-{2}", 
                      new Object[]{threadName, minYear, maxYear});
            long startTime = System.currentTimeMillis();
            
            try {
                List<Author> authors = repo.findByBirthYearRange(minYear, maxYear);
                long count = authors.size();
                
                long endTime = System.currentTimeMillis();
                logger.log(Level.INFO, "Thread {0} finished finding. Found {1} authors in {2} ms", 
                          new Object[]{threadName, count, (endTime - startTime)});
                
                return new ProcessingResult("FindAuthorsByBirthYearRange(" + minYear + "-" + maxYear + ")", 
                                         count, endTime - startTime, threadName);
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Thread {0} error finding authors: {1}", 
                          new Object[]{threadName, e.getMessage()});
                return new ProcessingResult("FindAuthorsByBirthYearRange(" + minYear + "-" + maxYear + ")", 
                                         0, 0, threadName);
            }
        }, executor);
    }
    
    public CompletableFuture<ProcessingResult> calculateAverageBirthYear(AuthorRepository repo) {
        return CompletableFuture.supplyAsync(() -> {
            String threadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started calculating average birth year", threadName);
            long startTime = System.currentTimeMillis();
            
            try {
                double average = repo.getAverageBirthYear();
                long count = repo.size();
                
                long endTime = System.currentTimeMillis();
                logger.log(Level.INFO, "Thread {0} finished calculating. Average: {1}, Total authors: {2}, Time: {3} ms", 
                          new Object[]{threadName, average, count, (endTime - startTime)});
                
                return new ProcessingResult("CalculateAverageBirthYear", (long)average, 
                                         endTime - startTime, threadName);
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Thread {0} error calculating average: {1}", 
                          new Object[]{threadName, e.getMessage()});
                return new ProcessingResult("CalculateAverageBirthYear", 0, 0, threadName);
            }
        }, executor);
    }
    
    public Future<Long> processWithCallable(Callable<Long> task, String taskName) {
        String threadName = Thread.currentThread().getName();
        logger.log(Level.INFO, "Submitting Callable task: {0}", taskName);
        
        return executor.submit(() -> {
            String execThreadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started executing Callable: {1}", 
                      new Object[]{execThreadName, taskName});
            long startTime = System.currentTimeMillis();
            
            try {
                Long result = task.call();
                long endTime = System.currentTimeMillis();
                logger.log(Level.INFO, "Thread {0} finished Callable: {1}. Result: {2}, Time: {3} ms", 
                          new Object[]{execThreadName, taskName, result, (endTime - startTime)});
                return result;
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Thread {0} error in Callable {1}: {2}", 
                          new Object[]{execThreadName, taskName, e.getMessage()});
                return 0L;
            }
        });
    }
    
    public void processWithRunnable(Runnable task, String taskName) {
        String threadName = Thread.currentThread().getName();
        logger.log(Level.INFO, "Submitting Runnable task: {0}", taskName);
        
        executor.submit(() -> {
            String execThreadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started executing Runnable: {1}", 
                      new Object[]{execThreadName, taskName});
            long startTime = System.currentTimeMillis();
            
            try {
                task.run();
                long endTime = System.currentTimeMillis();
                logger.log(Level.INFO, "Thread {0} finished Runnable: {1}. Time: {2} ms", 
                          new Object[]{execThreadName, taskName, (endTime - startTime)});
            } catch (Exception e) {
                logger.log(Level.SEVERE, "Thread {0} error in Runnable {1}: {2}", 
                          new Object[]{execThreadName, taskName, e.getMessage()});
            }
        });
    }
    
    public CompletableFuture<List<ProcessingResult>> processAllAsync(BookRepository bookRepo, 
                                                                    ReaderRepository readerRepo,
                                                                    AuthorRepository authorRepo) {
        List<CompletableFuture<ProcessingResult>> futures = new ArrayList<>();
        
        futures.add(filterBooksByStatus(bookRepo, BookStatus.AVAILABLE));
        futures.add(filterBooksByStatus(bookRepo, BookStatus.CHECKED_OUT));
        futures.add(countReadersByFirstName(readerRepo, "John"));
        futures.add(findAuthorsByBirthYearRange(authorRepo, 1900, 1950));
        futures.add(calculateAverageBirthYear(authorRepo));
        
        return CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
            .thenApply(v -> futures.stream()
                .map(f -> {
                    try {
                        return f.get();
                    } catch (Exception e) {
                        logger.log(Level.SEVERE, "Error getting processing result: {0}", e.getMessage());
                        return new ProcessingResult("Error", 0, 0, "Unknown");
                    }
                })
                .collect(Collectors.toList()));
    }
    
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(60, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
        logger.log(Level.INFO, "DataProcessor executor shutdown");
    }
}

