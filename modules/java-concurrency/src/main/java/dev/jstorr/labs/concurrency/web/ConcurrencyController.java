package dev.jstorr.labs.concurrency.web;

import dev.jstorr.labs.concurrency.domain.service.CpuBoundService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;

@RestController
@RequestMapping("/concurrency")
public class ConcurrencyController {

    private final CpuBoundService cpu;


    public ConcurrencyController(CpuBoundService cpu) {
        this.cpu = cpu;
    }

    /**
     * CPU-bound demo using a fixed-size pool of *platform* threads.
     *
     * <p>What to observe when you call: GET /concurrency/cpu/platform?rounds=50000&tasks=8</p>
     * <ul>
     *   <li>We create independent hashing jobs (pure CPU, no I/O).</li>
     *   <li>They are executed on a fixed pool of 8 platform threads—extra tasks wait in a queue.</li>
     *   <li>Throughput is limited by available CPU cores. Adding more tasks increases queueing, not CPU speed.</li>
     * </ul>
     *
     * @param rounds how much CPU work each task does (higher = slower). Default uses a plain integer string
     *               (no underscores) because Spring converts from String to int; "50_000" would fail to parse.
     * @param tasks  how many concurrent tasks to execute (more than 8 will queue behind the pool).
     */
    @GetMapping("/cpu/platform")
    public List<String> cpuPlatform(@RequestParam(defaultValue = "50000") int rounds,
                                    @RequestParam(defaultValue = "8") int tasks) throws Exception {
        // 1) Build N callables. Each callable does CPU-only work (repeated SHA-256 hashing).
        // these callables will be executed by the ExecutorService
        List<Callable<String>> callables = new ArrayList<>();
        for (int i = 0; i < tasks; i++) {
            String input = "task-" + i + "-" + Instant.now(); // unique seed for each task
            callables.add(() -> cpu.crunch(input, rounds));     // returns the final hex digest
        }

        // 2) Execute on a bounded pool of 8 *platform* threads.
        //    - If tasks <= 8, they run in parallel.
        //    - If tasks > 8, the extras wait in the executor's queue until a thread is free.
        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            // 3) Submit all tasks and block until *all* complete.
            //    invokeAll(...) returns a List<Future<?>> in the same order as the callables.
            return pool.invokeAll(callables).stream()
                    // 4) For each Future, .get() blocks until the corresponding task finishes, then we map to its result.
                    .map(f -> {
                        try { return f.get(); }
                        catch (Exception e) { throw new RuntimeException(e); }
                    })
                    .toList();
        }
    }

    /**
     * CPU-bound demo using a *virtual-thread-per-task* executor, with a CPU cap.
     *
     * <p>We still spawn one virtual thread per task (cheap), but we gate actual CPU work
     * with a semaphore to avoid oversubscribing carriers/cores. This preserves the ergonomics
     * of virtual threads (no queues, great burst handling) while keeping runnable CPU concurrency
     * around the number of cores for predictable latency.</p>
     *
     * <p>Try: GET /concurrency/cpu/virtual?rounds=50000&amp;tasks=1000</p>
     */
    @GetMapping("/cpu/virtual")
    public List<String> cpuVirtual(@RequestParam(defaultValue = "50000") int rounds,
                                   @RequestParam(defaultValue = "1000") int tasks) throws Exception {
        // Gate: limit how many tasks are actively running CPU cycles at once.
        // Use #cores as a sensible default (never below 1).
        int permits = Math.max(1, Runtime.getRuntime().availableProcessors());
        Semaphore gate = new Semaphore(permits);

        // 1) Build N callables. Still "recipes" of work; nothing runs yet.
        List<Callable<String>> callables = new ArrayList<>();
        for (int i = 0; i < tasks; i++) {
            String input = "task-" + i + "-" + Instant.now(); // unique seed for each task
            callables.add(() -> {
                // Acquire a CPU "slot" before doing CPU-bound work.
                gate.acquire();
                try {
                    // Log the virtual thread identity (true) and the underlying thread info.
                    System.out.printf("start %s | isVirtual=%s | thread=%s%n",
                            input, Thread.currentThread().isVirtual(), Thread.currentThread());

                    // Do the CPU-bound work. Because this doesn't park, the vthread will occupy
                    // a carrier while running—but only 'permits' tasks can run concurrently.
                    return cpu.crunch(input, rounds);
                } finally {
                    // Always release the slot so queued vthreads can make progress.
                    gate.release();
                }
            });
        }

        // 2) Create an executor that spawns a *new virtual thread per submitted task*.
        try (ExecutorService vt = Executors.newVirtualThreadPerTaskExecutor()) {
            // 3) Submit all tasks and wait for *all* to complete.
            return vt.invokeAll(callables).stream()
                    // 4) f.get() just unwraps results (work already done by the time invokeAll returns).
                    .map(f -> {
                        try { return f.get(); }
                        catch (Exception e) { throw new RuntimeException(e); }
                    })
                    .toList();
        }
    }

}
