import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

public class Bank {
    private static final int ACCOUNT_COUNT = 100;
    private static final int THREAD_COUNT = 3000;

    public static class Account {
        private static final AtomicLong NEXT_ID = new AtomicLong();
        private final long id = NEXT_ID.getAndIncrement();
        private final ReentrantLock lock = new ReentrantLock();
        private long balance;

        public Account(long balance) {
            if (balance < 0) {
                throw new IllegalArgumentException("Negative balance");
            }
            this.balance = balance;
        }

        public long getBalance() {
            lock.lock();
            try {
                return balance;
            } finally {
                lock.unlock();
            }
        }
    }

    public void transfer(Account from, Account to, int amount) {
        if (amount <= 0 || from == to) {
            return;
        }

        // Однаковий порядок блокування усуває можливість deadlock.
        Account first = from.id < to.id ? from : to;
        Account second = from.id < to.id ? to : from;

        first.lock.lock();
        try {
            second.lock.lock();
            try {
                if (from.balance >= amount) {
                    long newBalance = Math.addExact(to.balance, amount);
                    from.balance -= amount;
                    to.balance = newBalance;
                }
            } finally {
                second.lock.unlock();
            }
        } finally {
            first.lock.unlock();
        }
    }

    // Паралельний підрахунок загальної суми за допомогою Fork/Join.
    private static class SumTask extends RecursiveTask<Long> {
        private final Account[] accounts;
        private final int start;
        private final int end;

        SumTask(Account[] accounts, int start, int end) {
            this.accounts = accounts;
            this.start = start;
            this.end = end;
        }

        @Override
        protected Long compute() {
            if (end - start <= 10) {
                long sum = 0;
                for (int i = start; i < end; i++) {
                    sum += accounts[i].getBalance();
                }
                return sum;
            }

            int middle = (start + end) / 2;
            SumTask left = new SumTask(accounts, start, middle);
            SumTask right = new SumTask(accounts, middle, end);
            left.fork();
            long rightSum = right.compute();
            return left.join() + rightSum;
        }
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        Bank bank = new Bank();
        Account[] accounts = new Account[ACCOUNT_COUNT];

        for (int i = 0; i < accounts.length; i++) {
            accounts[i] = new Account(
                    ThreadLocalRandom.current().nextInt(1000, 10001));
        }

        ForkJoinPool sumPool = new ForkJoinPool();
        try {
            // Суму підраховуємо лише до та після всіх переказів.
            long before = sumPool.invoke(new SumTask(accounts, 0, accounts.length));
            System.out.println("Total before transfers: " + before);

            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<>();

            // Java 21: кожен переказ виконується в окремому віртуальному потоці.
            try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
                try {
                    for (int i = 0; i < THREAD_COUNT; i++) {
                        futures.add(executor.submit(() -> {
                            start.await();
                            ThreadLocalRandom random = ThreadLocalRandom.current();
                            int from = random.nextInt(accounts.length);
                            int to = random.nextInt(accounts.length - 1);
                            if (to >= from) {
                                to++;
                            }
                            int amount = random.nextInt(1, 1001);
                            bank.transfer(accounts[from], accounts[to], amount);
                            return null;
                        }));
                    }
                } finally {
                    start.countDown();
                }

                for (Future<?> future : futures) {
                    future.get();
                }
            }

            long after = sumPool.invoke(new SumTask(accounts, 0, accounts.length));
            System.out.println("Total after transfers: " + after);
            System.out.println("Number of threads: " + THREAD_COUNT);

            boolean nonNegative = true;
            for (Account account : accounts) {
                if (account.getBalance() < 0) {
                    nonNegative = false;
                    break;
                }
            }

            System.out.println("All balances are non-negative: " + nonNegative);
            System.out.println("Validation result: "
                    + (before == after && nonNegative ? "Success" : "Error"));
        } finally {
            sumPool.shutdown();
        }
    }
}
