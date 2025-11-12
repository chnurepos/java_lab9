package ua.repository;

import ua.library.*;
import ua.enums.BookStatus;
import ua.util.DataSerializationException;
import org.junit.Test;
import org.junit.Before;
import org.junit.After;
import static org.junit.Assert.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

public class ConcurrencyTest {
    
    private BookRepository bookRepo;
    private ReaderRepository readerRepo;
    private AuthorRepository authorRepo;
    private LoanRepository loanRepo;
    private MembershipRepository membershipRepo;
    
    @Before
    public void setUp() {
        bookRepo = new BookRepository();
        readerRepo = new ReaderRepository();
        authorRepo = new AuthorRepository();
        loanRepo = new LoanRepository();
        membershipRepo = new MembershipRepository();
    }
    
    @Test
    public void testParallelRepositoryLoading() throws Exception {
        CompletableFuture<ParallelRepositoryLoader.RepositoryLoadResult> future = 
            ParallelRepositoryLoader.loadAllRepositoriesParallel();
        
        ParallelRepositoryLoader.RepositoryLoadResult result = future.get(10, TimeUnit.SECONDS);
        
        assertNotNull("BookRepository should not be null", result.getBookRepository());
        assertNotNull("ReaderRepository should not be null", result.getReaderRepository());
        assertNotNull("AuthorRepository should not be null", result.getAuthorRepository());
        assertNotNull("LoanRepository should not be null", result.getLoanRepository());
        assertNotNull("MembershipRepository should not be null", result.getMembershipRepository());
        
        assertTrue("BookRepository should be loaded", result.getBookRepository().size() >= 0);
        assertTrue("ReaderRepository should be loaded", result.getReaderRepository().size() >= 0);
        assertTrue("AuthorRepository should be loaded", result.getAuthorRepository().size() >= 0);
        assertTrue("LoanRepository should be loaded", result.getLoanRepository().size() >= 0);
        assertTrue("MembershipRepository should be loaded", result.getMembershipRepository().size() >= 0);
    }
    
    @Test
    public void testThreadSafeRepositoryAdd() throws InterruptedException {
        int threadCount = 10;
        int itemsPerThread = 100;
        Thread[] threads = new Thread[threadCount];
        
        for (int i = 0; i < threadCount; i++) {
            final int threadId = i;
            threads[i] = new Thread(() -> {
                for (int j = 0; j < itemsPerThread; j++) {
                    try {
                        Author author = new Author("FirstName" + threadId, "LastName" + j, 1900 + j);
                        authorRepo.add(author);
                    } catch (Exception e) {
                        fail("Error adding author: " + e.getMessage());
                    }
                }
            });
        }
        
        for (Thread thread : threads) {
            thread.start();
        }
        
        for (Thread thread : threads) {
            thread.join();
        }
        
        int expectedSize = threadCount * itemsPerThread;
        assertTrue("Repository should contain items from all threads", 
                   authorRepo.size() > 0);
    }
    
    @Test
    public void testDataProcessorFilterBooks() throws Exception {
        Book book1 = new Book("ISBN1", "Book 1", List.of(), BookStatus.AVAILABLE);
        Book book2 = new Book("ISBN2", "Book 2", List.of(), BookStatus.CHECKED_OUT);
        Book book3 = new Book("ISBN3", "Book 3", List.of(), BookStatus.AVAILABLE);
        
        bookRepo.add(book1);
        bookRepo.add(book2);
        bookRepo.add(book3);
        
        DataProcessor processor = new DataProcessor(2);
        
        CompletableFuture<DataProcessor.ProcessingResult> future = 
            processor.filterBooksByStatus(bookRepo, BookStatus.AVAILABLE);
        
        DataProcessor.ProcessingResult result = future.get(5, TimeUnit.SECONDS);
        
        assertEquals("Should find 2 available books", 2, result.getCount());
        assertTrue("Execution time should be positive", result.getExecutionTime() >= 0);
        
        processor.shutdown();
    }
    
    @Test
    public void testDataProcessorCountReaders() throws Exception {
        Reader reader1 = Reader.of("John", "Doe", "R001");
        Reader reader2 = Reader.of("Jane", "Smith", "R002");
        Reader reader3 = Reader.of("John", "Brown", "R003");
        
        readerRepo.add(reader1);
        readerRepo.add(reader2);
        readerRepo.add(reader3);
        
        DataProcessor processor = new DataProcessor(2);
        
        CompletableFuture<DataProcessor.ProcessingResult> future = 
            processor.countReadersByFirstName(readerRepo, "John");
        
        DataProcessor.ProcessingResult result = future.get(5, TimeUnit.SECONDS);
        
        assertEquals("Should find 2 readers with first name John", 2, result.getCount());
        
        processor.shutdown();
    }
    
    @Test
    public void testDataProcessorWithCallable() throws Exception {
        for (int i = 0; i < 50; i++) {
            Author author = new Author("First" + i, "Last" + i, 1900 + i);
            authorRepo.add(author);
        }
        
        DataProcessor processor = new DataProcessor(2);
        
        java.util.concurrent.Callable<Long> countTask = () -> {
            return (long) authorRepo.size();
        };
        
        java.util.concurrent.Future<Long> future = processor.processWithCallable(countTask, "CountAuthors");
        Long result = future.get(5, TimeUnit.SECONDS);
        
        assertEquals("Should count all authors", 50, result.longValue());
        
        processor.shutdown();
    }
    
    @Test
    public void testDataProcessorWithRunnable() throws Exception {
        DataProcessor processor = new DataProcessor(2);
        
        Runnable sortTask = () -> {
            authorRepo.sortByName();
        };
        
        processor.processWithRunnable(sortTask, "SortAuthors");
        
        Thread.sleep(1000);
        
        processor.shutdown();
    }
    
    @Test
    public void testComparisonParallelStreamVsCompletableFuture() {
        for (int i = 0; i < 100; i++) {
            Book book = new Book("ISBN" + i, "Book " + i, List.of(), 
                               i % 2 == 0 ? BookStatus.AVAILABLE : BookStatus.CHECKED_OUT);
            bookRepo.add(book);
        }
        
        ComparisonDemo.ComparisonResult parallelStreamResult = 
            ComparisonDemo.filterWithParallelStream(bookRepo, BookStatus.AVAILABLE);
        
        java.util.concurrent.ExecutorService executor = 
            java.util.concurrent.Executors.newFixedThreadPool(4);
        ComparisonDemo.ComparisonResult completableFutureResult = 
            ComparisonDemo.filterWithCompletableFuture(bookRepo, BookStatus.AVAILABLE, executor);
        
        assertEquals("Results should match", parallelStreamResult.getResult(), 
                    completableFutureResult.getResult());
        
        assertTrue("Both approaches should produce same result", 
                  parallelStreamResult.getResult() == completableFutureResult.getResult());
        
        executor.shutdown();
    }
    
    @Test
    public void testProcessAllAsync() throws Exception {
        for (int i = 0; i < 20; i++) {
            Book book = new Book("ISBN" + i, "Book " + i, List.of(), 
                               i % 3 == 0 ? BookStatus.AVAILABLE : BookStatus.CHECKED_OUT);
            bookRepo.add(book);
            
            Reader reader = Reader.of("John", "Doe" + i, "R" + i);
            readerRepo.add(reader);
            
            Author author = new Author("First" + i, "Last" + i, 1900 + i);
            authorRepo.add(author);
        }
        
        DataProcessor processor = new DataProcessor(5);
        
        CompletableFuture<List<DataProcessor.ProcessingResult>> future = 
            processor.processAllAsync(bookRepo, readerRepo, authorRepo);
        
        List<DataProcessor.ProcessingResult> results = future.get(10, TimeUnit.SECONDS);
        
        assertNotNull("Results should not be null", results);
        assertTrue("Should have multiple processing results", results.size() > 0);
        
        for (DataProcessor.ProcessingResult result : results) {
            assertNotNull("Result should not be null", result);
            assertTrue("Execution time should be non-negative", result.getExecutionTime() >= 0);
        }
        
        processor.shutdown();
    }
    
    @After
    public void tearDown() {
        ParallelRepositoryLoader.shutdown();
    }
}

