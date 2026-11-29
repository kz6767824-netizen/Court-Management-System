package com.ejudiciary.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Many threads asking for numbers at once must never get a duplicate and never skip one.
 * NOT @Transactional on purpose: every next(...) call is its own real, committed transaction, as in production.
 */
@SpringBootTest
@ActiveProfiles("test")
class NumberGeneratorConcurrencyTest {

    private static final int THREADS = 20;
    private static final int CALLS_PER_THREAD = 5;

    @Autowired NumberGenerator generator;
    @Autowired Clock clock;

    @Test
    void concurrentCallsGetDistinctGaplessNumbers() throws Exception {
        int year = LocalDate.now(clock).getYear();
        List<String> all = new ArrayList<>();
        all.add(generator.next("CONC"));                         // first use creates the counter row (single thread)

        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<List<String>>> futures = new ArrayList<>();
        for (int t = 0; t < THREADS; t++) {
            futures.add(pool.submit(() -> {
                start.await();
                List<String> mine = new ArrayList<>();
                for (int i = 0; i < CALLS_PER_THREAD; i++) {
                    mine.add(generator.next("CONC"));
                }
                return mine;
            }));
        }
        start.countDown();
        for (Future<List<String>> future : futures) {
            all.addAll(future.get(60, TimeUnit.SECONDS));
        }
        pool.shutdown();

        int total = 1 + THREADS * CALLS_PER_THREAD;
        List<String> expected = IntStream.rangeClosed(1, total)
                .mapToObj(n -> String.format(Locale.ROOT, "CONC-%d-%04d", year, n))
                .toList();
        assertThat(all).hasSize(total).containsExactlyInAnyOrderElementsOf(expected);
    }
}
