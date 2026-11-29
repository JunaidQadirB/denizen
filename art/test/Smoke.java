import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

// Broader runtime checks beyond Hello: each line prints "ok <name>" or
// "FAIL <name>: <reason>", and the exit code is the number of failures.
public class Smoke {
    private static int failures = 0;

    interface Check { void run() throws Throwable; }

    private static void check(String name, Check c) {
        try {
            c.run();
            System.out.println("ok " + name);
        } catch (Throwable t) {
            failures++;
            System.out.println("FAIL " + name + ": " + t);
        }
    }

    private static void expect(boolean cond, String what) {
        if (!cond) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        check("collections", () -> {
            Map<String, Integer> m = new HashMap<>();
            for (int i = 0; i < 1000; i++) m.put("k" + i, i);
            expect(m.get("k742") == 742, "map lookup");
            List<Integer> l = new ArrayList<>(m.values());
            l.sort(Integer::compare);
            expect(l.get(999) == 999, "sort");
        });
        check("exceptions", () -> {
            try {
                Object o = null;
                o.hashCode();
                throw new AssertionError("no NPE");
            } catch (NullPointerException expected) {
                expect(expected.getStackTrace().length > 0, "stack trace");
            }
            try {
                int[] a = new int[2];
                a[3] = 1;
                throw new AssertionError("no AIOOBE");
            } catch (ArrayIndexOutOfBoundsException expected) {
                // ok
            }
        });
        check("string-format", () -> {
            String s = String.format("%d %.2f %s %x", 42, 3.14159, "art", 255);
            expect(s.equals("42 3.14 art ff"), "got '" + s + "'");
        });
        check("reflection", () -> {
            Method m = String.class.getMethod("toUpperCase");
            expect("MAC".equals(m.invoke("mac")), "invoke");
        });
        check("method-handles", () -> {
            // invoke-polymorphic copies reference arguments between frames.
            java.lang.invoke.MethodHandle concat = java.lang.invoke.MethodHandles.lookup()
                    .findVirtual(String.class, "concat",
                            java.lang.invoke.MethodType.methodType(String.class, String.class));
            String s = (String) concat.invokeExact("mac", "OS");
            expect("macOS".equals(s), "got " + s);
        });
        check("threads-sync", () -> {
            final AtomicInteger counter = new AtomicInteger();
            final Object lock = new Object();
            final int[] plain = {0};
            Thread[] ts = new Thread[4];
            for (int i = 0; i < ts.length; i++) {
                ts[i] = new Thread(() -> {
                    for (int j = 0; j < 10000; j++) {
                        counter.incrementAndGet();
                        synchronized (lock) { plain[0]++; }
                    }
                });
                ts[i].start();
            }
            for (Thread t : ts) t.join();
            expect(counter.get() == 40000 && plain[0] == 40000,
                   "counter=" + counter.get() + " plain=" + plain[0]);
        });
        check("threads-gc-stress", () -> {
            // Many threads allocating, locking and resolving classes while another thread
            // forces GCs: exercises suspend-all, the mutator lock and the reader-writer locks.
            final AtomicInteger done = new AtomicInteger();
            final String[] names = {"java.util.TreeMap", "java.util.LinkedList",
                    "java.util.concurrent.ConcurrentHashMap", "java.text.SimpleDateFormat"};
            Thread[] ts = new Thread[8];
            for (int i = 0; i < ts.length; i++) {
                final int id = i;
                ts[i] = new Thread(() -> {
                    try {
                        Map<Integer, String> m = new HashMap<>();
                        for (int j = 0; j < 20000; j++) {
                            m.put(j % 512, "v" + j);
                            synchronized (m) { m.get(j % 512); }
                            if (j % 2000 == 0) Class.forName(names[(id + j) % names.length]);
                        }
                        done.incrementAndGet();
                    } catch (ClassNotFoundException e) {
                        throw new RuntimeException(e);
                    }
                });
                ts[i].start();
            }
            Thread gc = new Thread(() -> {
                while (done.get() < 8) {
                    Runtime.getRuntime().gc();
                    try { Thread.sleep(5); } catch (InterruptedException e) { return; }
                }
            });
            gc.start();
            long deadline = System.currentTimeMillis() + 60000;
            for (Thread t : ts) t.join(Math.max(1, deadline - System.currentTimeMillis()));
            gc.join(5000);
            expect(done.get() == 8, "finished " + done.get() + "/8 (deadlock or crash?)");
        });
        check("wait-notify", () -> {
            final Object lock = new Object();
            final boolean[] ready = {false};
            Thread t = new Thread(() -> {
                synchronized (lock) { ready[0] = true; lock.notifyAll(); }
            });
            synchronized (lock) {
                t.start();
                long deadline = System.currentTimeMillis() + 5000;
                while (!ready[0] && System.currentTimeMillis() < deadline) lock.wait(100);
            }
            t.join();
            expect(ready[0], "notify not received");
        });
        check("park-unpark", () -> {
            CountDownLatch latch = new CountDownLatch(1);
            Thread t = new Thread(latch::countDown);
            t.start();
            expect(latch.await(5, TimeUnit.SECONDS), "latch timed out");
        });
        check("executor", () -> {
            ExecutorService ex = Executors.newFixedThreadPool(2);
            Future<Integer> f = ex.submit(() -> 6 * 7);
            expect(f.get(5, TimeUnit.SECONDS) == 42, "future");
            ex.shutdown();
            expect(ex.awaitTermination(5, TimeUnit.SECONDS), "shutdown");
        });
        check("sleep-time", () -> {
            long t0 = System.nanoTime();
            Thread.sleep(50);
            long ms = (System.nanoTime() - t0) / 1000000;
            expect(ms >= 45 && ms < 2000, "slept " + ms + "ms");
        });
        check("file-io", () -> {
            File f = File.createTempFile("art-smoke", ".txt");
            try (FileOutputStream out = new FileOutputStream(f)) {
                out.write("héllo".getBytes(StandardCharsets.UTF_8));
            }
            byte[] buf = new byte[64];
            int n;
            try (FileInputStream in = new FileInputStream(f)) { n = in.read(buf); }
            expect(new String(buf, 0, n, StandardCharsets.UTF_8).equals("héllo"), "roundtrip");
            expect(f.delete(), "delete");
        });
        check("gc", () -> {
            List<byte[]> keep = new ArrayList<>();
            for (int i = 0; i < 2000; i++) {
                byte[] b = new byte[64 * 1024];
                if (i % 100 == 0) keep.add(b);
            }
            Runtime.getRuntime().gc();
            expect(keep.size() == 20, "kept");
        });
        check("fresh-memory-zeroed", () -> {
            // Freed large objects are released and reused; new arrays must read as zero.
            for (int round = 0; round < 20; round++) {
                byte[][] dirty = new byte[16][];
                for (int i = 0; i < dirty.length; i++) {
                    dirty[i] = new byte[256 * 1024];
                    java.util.Arrays.fill(dirty[i], (byte) 0x5a);
                }
                dirty = null;
                Runtime.getRuntime().gc();
                for (int i = 0; i < 16; i++) {
                    byte[] fresh = new byte[256 * 1024];
                    for (int j = 0; j < fresh.length; j += 4093) {
                        if (fresh[j] != 0) throw new AssertionError("round " + round + " byte " + j);
                    }
                }
            }
        });
        check("properties", () -> {
            expect(System.getProperty("java.vm.name") != null, "java.vm.name");
            expect(System.getProperty("line.separator").equals("\n"), "line.separator");
        });
        System.out.println(failures == 0 ? "SMOKE PASS" : "SMOKE FAIL " + failures);
        System.exit(failures);
    }
}
