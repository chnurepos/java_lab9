package ua.repository;

import ua.util.DataSerializationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.logging.Logger;
import java.util.logging.Level;

public class ParallelRepositoryLoader {
    
    private static final Logger logger = Logger.getLogger(ParallelRepositoryLoader.class.getName());
    private static final ExecutorService executor = Executors.newFixedThreadPool(5);
    
    public static class RepositoryLoadResult {
        private final BookRepository bookRepository;
        private final ReaderRepository readerRepository;
        private final AuthorRepository authorRepository;
        private final LoanRepository loanRepository;
        private final MembershipRepository membershipRepository;
        
        public RepositoryLoadResult(BookRepository bookRepository, ReaderRepository readerRepository,
                                   AuthorRepository authorRepository, LoanRepository loanRepository,
                                   MembershipRepository membershipRepository) {
            this.bookRepository = bookRepository;
            this.readerRepository = readerRepository;
            this.authorRepository = authorRepository;
            this.loanRepository = loanRepository;
            this.membershipRepository = membershipRepository;
        }
        
        public BookRepository getBookRepository() { return bookRepository; }
        public ReaderRepository getReaderRepository() { return readerRepository; }
        public AuthorRepository getAuthorRepository() { return authorRepository; }
        public LoanRepository getLoanRepository() { return loanRepository; }
        public MembershipRepository getMembershipRepository() { return membershipRepository; }
    }
    
    public static CompletableFuture<RepositoryLoadResult> loadAllRepositoriesParallel() {
        logger.log(Level.INFO, "Starting parallel loading of all repositories");
        long startTime = System.currentTimeMillis();
        
        CompletableFuture<BookRepository> booksFuture = CompletableFuture.supplyAsync(() -> {
            String threadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started loading BookRepository", threadName);
            try {
                BookRepository repo = RepositorySerializer.loadBookRepository();
                logger.log(Level.INFO, "Thread {0} finished loading BookRepository with {1} books", 
                          new Object[]{threadName, repo.size()});
                return repo;
            } catch (DataSerializationException e) {
                logger.log(Level.SEVERE, "Thread {0} error loading BookRepository: {1}", 
                          new Object[]{threadName, e.getMessage()});
                return new BookRepository();
            }
        }, executor);
        
        CompletableFuture<ReaderRepository> readersFuture = CompletableFuture.supplyAsync(() -> {
            String threadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started loading ReaderRepository", threadName);
            try {
                ReaderRepository repo = RepositorySerializer.loadReaderRepository();
                logger.log(Level.INFO, "Thread {0} finished loading ReaderRepository with {1} readers", 
                          new Object[]{threadName, repo.size()});
                return repo;
            } catch (DataSerializationException e) {
                logger.log(Level.SEVERE, "Thread {0} error loading ReaderRepository: {1}", 
                          new Object[]{threadName, e.getMessage()});
                return new ReaderRepository();
            }
        }, executor);
        
        CompletableFuture<AuthorRepository> authorsFuture = CompletableFuture.supplyAsync(() -> {
            String threadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started loading AuthorRepository", threadName);
            try {
                AuthorRepository repo = RepositorySerializer.loadAuthorRepository();
                logger.log(Level.INFO, "Thread {0} finished loading AuthorRepository with {1} authors", 
                          new Object[]{threadName, repo.size()});
                return repo;
            } catch (DataSerializationException e) {
                logger.log(Level.SEVERE, "Thread {0} error loading AuthorRepository: {1}", 
                          new Object[]{threadName, e.getMessage()});
                return new AuthorRepository();
            }
        }, executor);
        
        CompletableFuture<LoanRepository> loansFuture = CompletableFuture.supplyAsync(() -> {
            String threadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started loading LoanRepository", threadName);
            try {
                LoanRepository repo = RepositorySerializer.loadLoanRepository();
                logger.log(Level.INFO, "Thread {0} finished loading LoanRepository with {1} loans", 
                          new Object[]{threadName, repo.size()});
                return repo;
            } catch (DataSerializationException e) {
                logger.log(Level.SEVERE, "Thread {0} error loading LoanRepository: {1}", 
                          new Object[]{threadName, e.getMessage()});
                return new LoanRepository();
            }
        }, executor);
        
        CompletableFuture<MembershipRepository> membershipsFuture = CompletableFuture.supplyAsync(() -> {
            String threadName = Thread.currentThread().getName();
            logger.log(Level.INFO, "Thread {0} started loading MembershipRepository", threadName);
            try {
                MembershipRepository repo = RepositorySerializer.loadMembershipRepository();
                logger.log(Level.INFO, "Thread {0} finished loading MembershipRepository with {1} memberships", 
                          new Object[]{threadName, repo.size()});
                return repo;
            } catch (DataSerializationException e) {
                logger.log(Level.SEVERE, "Thread {0} error loading MembershipRepository: {1}", 
                          new Object[]{threadName, e.getMessage()});
                return new MembershipRepository();
            }
        }, executor);
        
        return CompletableFuture.allOf(booksFuture, readersFuture, authorsFuture, loansFuture, membershipsFuture)
            .thenApply(v -> {
                long endTime = System.currentTimeMillis();
                logger.log(Level.INFO, "All repositories loaded in parallel. Total time: {0} ms", 
                          (endTime - startTime));
                try {
                    return new RepositoryLoadResult(
                        booksFuture.get(),
                        readersFuture.get(),
                        authorsFuture.get(),
                        loansFuture.get(),
                        membershipsFuture.get()
                    );
                } catch (Exception e) {
                    logger.log(Level.SEVERE, "Error combining repository results: {0}", e.getMessage());
                    return new RepositoryLoadResult(
                        new BookRepository(),
                        new ReaderRepository(),
                        new AuthorRepository(),
                        new LoanRepository(),
                        new MembershipRepository()
                    );
                }
            });
    }
    
    public static void shutdown() {
        executor.shutdown();
        logger.log(Level.INFO, "ParallelRepositoryLoader executor shutdown");
    }
}

