import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.ThreadLocalRandom;

public class Mtask {

    private static final int ARRAY_SIZE = 1_000_000;
    private static final int THRESHOLD = 20;

    static class ArraySumTask extends RecursiveTask<Long> {
        private final int[] array;
        private final int start;
        private final int end;

        public ArraySumTask(int[] array, int start, int end) {
            this.array = array;
            this.start = start;
            this.end = end;
        }

        @Override
        protected Long compute() {
            if (end - start < THRESHOLD) {
                long sum = 0;
                for (int i = start; i < end; i++) {
                    sum += array[i];
                }
                return sum;
            }

            int mid = start + (end - start) / 2;
            ArraySumTask leftTask = new ArraySumTask(array, start, mid);
            ArraySumTask rightTask = new ArraySumTask(array, mid, end);

            leftTask.fork();
            long rightResult = rightTask.compute();
            long leftResult = leftTask.join();

            return leftResult + rightResult;
        }
    }

    public static void main(String[] args) {
        int[] array = new int[ARRAY_SIZE];
        ThreadLocalRandom random = ThreadLocalRandom.current();

        for (int i = 0; i < ARRAY_SIZE; i++) {
            array[i] = random.nextInt(0, 101);
        }

        ForkJoinPool pool = new ForkJoinPool();
        ArraySumTask mainTask = new ArraySumTask(array, 0, array.length);

        long forkJoinSum = pool.invoke(mainTask);
        pool.shutdown();

        long sequentialSum = 0;
        for (int value : array) {
            sequentialSum += value;
        }

        System.out.println("ForkJoin sum: " + forkJoinSum);
        System.out.println("Sequential check: " + sequentialSum);
    }
}