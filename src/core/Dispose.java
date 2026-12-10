package core;

import java.util.function.BiConsumer;

public class Dispose extends Element {
    private final BiConsumer<Job, Double> onExit;

    public Dispose(String name, BiConsumer<Job, Double> onExit) {
        super(name);
        this.onExit = onExit;
    }

    @Override
    public void inAct(Job job) {
        quantity++;
        onExit.accept(job, tcurr);
    }
}
