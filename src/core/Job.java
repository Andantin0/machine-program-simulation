package core;

public class Job {
    private static final ThreadLocal<int[]> COUNTER = ThreadLocal.withInitial(() -> new int[1]);

    private final int id;
    private final double createTime;

    public Job(double createTime) {
        this.id = ++COUNTER.get()[0];
        this.createTime = createTime;
    }

    public int getId() {
        return id;
    }

    public double getCreateTime() {
        return createTime;
    }

    public static void resetCounter() {
        COUNTER.get()[0] = 0;
    }

    @Override
    public String toString() {
        return "#" + id;
    }
}
