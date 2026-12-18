package com.acadlytic.modules.results.importing;

import com.acadlytic.common.exception.AppException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Process-local parser concurrency admission control (DV-06-05).
 * Enforces per-College and per-JVM-instance concurrent parse limits.
 * Note: This is process-local; multi-instance deployments require external/distributed coordination.
 */
@Component
public class ResultParserAdmissionControl {
    private final Semaphore instanceSemaphore;
    private final ConcurrentHashMap<Long, Semaphore> collegeSemaphores = new ConcurrentHashMap<>();
    private final int maxPerCollege;

    public ResultParserAdmissionControl(ResultParserProperties properties) {
        this.instanceSemaphore = new Semaphore(Math.max(1, properties.getMaxConcurrentPerInstance()), true);
        this.maxPerCollege = Math.max(1, properties.getMaxConcurrentPerCollege());
    }

    public Permit acquire(long collegeId) {
        Semaphore collegeSem = collegeSemaphores.computeIfAbsent(collegeId, id -> new Semaphore(maxPerCollege, true));
        boolean collegeAcquired = false;
        boolean instanceAcquired = false;
        try {
            collegeAcquired = collegeSem.tryAcquire(50, TimeUnit.MILLISECONDS);
            if (!collegeAcquired) {
                throw new AppException("RESULT_PARSER_CONCURRENCY_LIMIT",
                        "Another spreadsheet parse is already in progress for this College.",
                        HttpStatus.TOO_MANY_REQUESTS);
            }
            instanceAcquired = instanceSemaphore.tryAcquire(50, TimeUnit.MILLISECONDS);
            if (!instanceAcquired) {
                throw new AppException("RESULT_PARSER_INSTANCE_BUSY",
                        "Parser capacity is currently busy; retry shortly.",
                        HttpStatus.TOO_MANY_REQUESTS);
            }
            return new Permit(collegeSem, instanceSemaphore);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new AppException("RESULT_PARSER_INTERRUPTED",
                    "Parser admission was interrupted.", HttpStatus.SERVICE_UNAVAILABLE);
        } finally {
            if (collegeAcquired && !instanceAcquired) {
                collegeSem.release();
            }
        }
    }

    public static final class Permit implements AutoCloseable {
        private final Semaphore collegeSemaphore;
        private final Semaphore instanceSemaphore;
        private boolean released;

        private Permit(Semaphore collegeSemaphore, Semaphore instanceSemaphore) {
            this.collegeSemaphore = collegeSemaphore;
            this.instanceSemaphore = instanceSemaphore;
        }

        @Override
        public void close() {
            if (!released) {
                released = true;
                instanceSemaphore.release();
                collegeSemaphore.release();
            }
        }
    }
}
