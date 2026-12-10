package core;

import java.util.function.Predicate;

public class Route {
    private final Element target;
    private final Predicate<Job> blocked;

    public Route(Element target) {
        this(target, job -> false);
    }

    public Route(Element target, Predicate<Job> blocked) {
        this.target = target;
        this.blocked = blocked;
    }

    public boolean isBlocked(Job job) {
        return blocked.test(job);
    }

    public Element getTarget() {
        return target;
    }
}
