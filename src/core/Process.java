package core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;

public class Process extends Element {
    public static final int FREE = 0, BUSY = 1, BLOCKED = 2;

    private final int channels;
    private final int maxQueue;
    private final ToDoubleFunction<Job> delay;
    private Comparator<Job> discipline;
    private Consumer<Job> onServiceComplete = job -> { };
    private final List<Route> routes = new ArrayList<>();

    private final int[] state;
    private final Job[] onDevice;
    private final double[] tnextDevice;
    private final double[] blockedSince;
    private final List<Job> queue = new ArrayList<>();

    private int arrivals = 0;
    private int failures = 0;
    private double sumQueue = 0;
    private double sumBusy = 0;
    private double sumBlocked = 0;
    private double statTime = 0;

    public Process(String name, int channels, int maxQueue, ToDoubleFunction<Job> delay) {
        super(name);
        this.channels = channels;
        this.maxQueue = maxQueue;
        this.delay = delay;
        this.state = new int[channels];
        this.onDevice = new Job[channels];
        this.tnextDevice = new double[channels];
        this.blockedSince = new double[channels];
        Arrays.fill(tnextDevice, Double.MAX_VALUE);
    }

    @Override
    public void inAct(Job job) {
        arrivals++;
        int free = freeDevice();
        if (free >= 0) {
            startService(free, job);
        } else if (queue.size() < maxQueue) {
            queue.add(job);
        } else {
            failures++;
        }
    }

    @Override
    public void outAct() {
        for (int i = 0; i < channels; i++) {
            if (state[i] == BUSY && tnextDevice[i] <= tcurr) {
                onServiceComplete.accept(onDevice[i]);
                state[i] = BLOCKED;
                tnextDevice[i] = Double.MAX_VALUE;
                blockedSince[i] = tcurr;
            }
        }
        updateTnext();
    }

    @Override
    public Job unblockCandidate() {
        int i = longestBlocked();
        if (i < 0) {
            return null;
        }
        Job job = onDevice[i];
        if (routes.isEmpty() || openRoute(job) != null) {
            return job;
        }
        return null;
    }

    @Override
    public boolean tryUnblock() {
        int i = longestBlocked();
        return i >= 0 && release(i);
    }

    private boolean release(int i) {
        Route route = openRoute(onDevice[i]);
        if (route == null && !routes.isEmpty()) {
            return false;
        }
        Job job = onDevice[i];
        quantity++;

        state[i] = FREE;
        onDevice[i] = null;
        tnextDevice[i] = Double.MAX_VALUE;
        if (route != null) {
            route.getTarget().inAct(job);
        }

        if (state[i] == FREE && !queue.isEmpty()) {
            startService(i, takeFromQueue());
        }
        updateTnext();
        return true;
    }

    private Route openRoute(Job job) {
        for (Route r : routes) {
            if (!r.isBlocked(job)) {
                return r;
            }
        }
        return null;
    }

    private void startService(int device, Job job) {
        state[device] = BUSY;
        onDevice[device] = job;
        tnextDevice[device] = tcurr + delay.applyAsDouble(job);
        updateTnext();
    }

    private Job takeFromQueue() {
        int best = 0;
        if (discipline != null) {
            for (int k = 1; k < queue.size(); k++) {
                if (discipline.compare(queue.get(k), queue.get(best)) < 0) {
                    best = k;
                }
            }
        }
        return queue.remove(best);
    }

    private int freeDevice() {
        for (int i = 0; i < channels; i++) {
            if (state[i] == FREE) {
                return i;
            }
        }
        return -1;
    }

    private int longestBlocked() {
        int c = -1;
        for (int i = 0; i < channels; i++) {
            if (state[i] == BLOCKED && (c < 0 || blockedSince[i] < blockedSince[c])) {
                c = i;
            }
        }
        return c;
    }

    private void updateTnext() {
        double min = Double.MAX_VALUE;
        for (double t : tnextDevice) {
            min = Math.min(min, t);
        }
        tnext = min;
    }

    private int count(int s) {
        int n = 0;
        for (int st : state) {
            if (st == s) {
                n++;
            }
        }
        return n;
    }

    @Override
    public void doStatistics(double delta) {
        sumQueue += queue.size() * delta;
        sumBusy += count(BUSY) * delta;
        sumBlocked += count(BLOCKED) * delta;
        statTime += delta;
    }

    @Override
    public String stateInfo() {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < channels; i++) {
            sb.append(state[i]);
        }
        sb.append(']');
        if (maxQueue > 0) {
            sb.append(" черга ").append(queue.size());
        }
        return sb.toString();
    }

    public double getMeanQueue() {
        if (statTime > 0) {
            return sumQueue / statTime;
        }
        return 0;
    }

    public double getMeanWaiting() {
        if (statTime > 0) {
            return (sumQueue + sumBlocked) / statTime;
        }
        return 0;
    }

    public double getUtilization() {
        if (statTime > 0) {
            return sumBusy / (channels * statTime);
        }
        return 0;
    }

    public double getMeanWaitTime() {
        if (arrivals > 0) {
            return (sumQueue + sumBlocked) / arrivals;
        }
        return 0;
    }

    public int getArrivals() {
        return arrivals;
    }

    public int getFailures() {
        return failures;
    }

    public int getQueueSize() {
        return queue.size();
    }

    public int getOccupiedCount() {
        return channels - count(FREE);
    }

    public boolean isOccupied() {
        return count(FREE) < channels;
    }

    public List<Job> jobsInside() {
        List<Job> list = new ArrayList<>(queue);
        for (Job j : onDevice) {
            if (j != null) {
                list.add(j);
            }
        }
        return list;
    }

    public void setDiscipline(Comparator<Job> discipline) {
        this.discipline = discipline;
    }

    public void setOnServiceComplete(Consumer<Job> action) {
        this.onServiceComplete = action;
    }

    public void setNextElement(Element nextElement) {
        routes.clear();
        routes.add(new Route(nextElement));
    }

    public void addRoute(Route route) {
        routes.add(route);
    }
}
