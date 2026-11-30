import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public class ProducerConsumer {
    private static final int BUFFER_CAPACITY = 10;
    private static final int MESSAGE_COUNT = 100;

    // Кільцевий буфер на основі замкненого зв'язного списку.
    private static class RingBuffer<T> {
        private static class Node<T> {
            T value;
            Node<T> next;
        }

        private Node<T> head;
        private Node<T> tail;
        private final ReentrantLock lock = new ReentrantLock();
        private final Condition notEmpty = lock.newCondition();
        private final Condition notFull = lock.newCondition();

        RingBuffer(int capacity) {
            if (capacity <= 0) {
                throw new IllegalArgumentException("Invalid capacity");
            }

            // Один додатковий вузол дозволяє розрізнити повний і порожній буфер.
            head = new Node<>();
            Node<T> current = head;
            for (int i = 0; i < capacity; i++) {
                current.next = new Node<>();
                current = current.next;
            }
            current.next = head;
            tail = head;
        }

        public void put(T value) throws InterruptedException {
            lock.lockInterruptibly();
            try {
                // Якщо наступний вузол є головним, буфер повний.
                while (tail.next == head) {
                    notFull.await();
                }
                tail.value = value;
                tail = tail.next;
                notEmpty.signal();
            } finally {
                lock.unlock();
            }
        }

        public T take() throws InterruptedException {
            lock.lockInterruptibly();
            try {
                // Якщо head == tail, буфер порожній.
                while (head == tail) {
                    notEmpty.await();
                }
                T value = head.value;
                head.value = null;
                head = head.next;
                notFull.signal();
                return value;
            } finally {
                lock.unlock();
            }
        }
    }

    private static class Producer implements Runnable {
        private final int id;
        private final RingBuffer<String> buffer;

        Producer(int id, RingBuffer<String> buffer) {
            this.id = id;
            this.buffer = buffer;
        }

        @Override
        public void run() {
            int number = 1;
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    buffer.put("Thread #" + id
                            + " generated message " + number++);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static class Consumer implements Runnable {
        private final int id;
        private final RingBuffer<String> first;
        private final RingBuffer<String> second;

        Consumer(int id, RingBuffer<String> first, RingBuffer<String> second) {
            this.id = id;
            this.first = first;
            this.second = second;
        }

        @Override
        public void run() {
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    String message = first.take();
                    second.put("Thread #" + id
                            + " transferred message: [" + message + "]");
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public static void main(String[] args) throws InterruptedException {
        System.setOut(new PrintStream(System.out, true, StandardCharsets.UTF_8));
        RingBuffer<String> first = new RingBuffer<>(BUFFER_CAPACITY);
        RingBuffer<String> second = new RingBuffer<>(BUFFER_CAPACITY);

        // П'ять потоків-генераторів.
        for (int i = 1; i <= 5; i++) {
            Thread thread = new Thread(new Producer(i, first));
            thread.setDaemon(true);
            thread.start();
        }

        // Два потоки, що перекладають повідомлення між буферами.
        for (int i = 6; i <= 7; i++) {
            Thread thread = new Thread(new Consumer(i, first, second));
            thread.setDaemon(true);
            thread.start();
        }

        // Головний потік виводить рівно 100 повідомлень.
        for (int i = 0; i < MESSAGE_COUNT; i++) {
            System.out.println(second.take());
        }
    }
}
