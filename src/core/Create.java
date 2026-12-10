package core;

import java.util.function.DoubleFunction;
import java.util.function.DoubleSupplier;

public class Create extends Element {
    private final DoubleSupplier interval;
    private final DoubleFunction<Job> jobFactory;
    private Element nextElement;

    public Create(String name, DoubleSupplier interval, DoubleFunction<Job> jobFactory, double firstArrival) {
        super(name);
        this.interval = interval;
        this.jobFactory = jobFactory;
        this.tnext = firstArrival;
    }

    @Override
    public void inAct(Job job) {
        throw new UnsupportedOperationException("У генератор запити не надходять");
    }

    @Override
    public void outAct() {
        super.outAct();
        tnext = tcurr + interval.getAsDouble();
        Job job = jobFactory.apply(tcurr);
        nextElement.inAct(job);
    }

    public void setNextElement(Element nextElement) {
        this.nextElement = nextElement;
    }
}
