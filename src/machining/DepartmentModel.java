package machining;

import core.Create;
import core.Dispose;
import core.Element;
import core.Job;
import core.Model;
import core.Process;
import core.Route;

import java.util.Comparator;
import java.util.List;

public class DepartmentModel {
    public static final int INFINITE = Integer.MAX_VALUE;

    public final Create create;
    public final Process q1;
    public final Process programming;
    public final Process q2;
    public final Process debugging;
    public final Process testing;
    public final Dispose exit;
    public final OrderStatistics stats = new OrderStatistics();
    public final Model model;
    private final Params params;

    public DepartmentModel(Strategy strategy) {
        this(strategy, Params.base());
    }

    public DepartmentModel(Strategy strategy, Params params) {
        Job.resetCounter();

        create = new Create("Надходження",
                params::nextArrivalInterval,
                t -> new Order(t, params),
                0.0);

        q1 = new Process("Q1", 1, INFINITE, j -> 0);
        this.params = params;

        int debugChannels = params.separateDebugger ? 1 : params.programmers;
        programming = new Process("D1", params.programmers, 0, j -> ((Order) j).getStageTime(0));
        q2 = new Process("Q2", 1, INFINITE, j -> 0);
        debugging = new Process("D2", debugChannels, 0, j -> ((Order) j).getStageTime(1));
        testing = new Process("D3", params.machines, INFINITE, j -> ((Order) j).getStageTime(2));
        exit = new Dispose("Вихід", stats::onExit);

        for (Process p : List.of(programming, debugging, testing)) {
            p.setOnServiceComplete(j -> ((Order) j).completeStage());
        }

        Comparator<Job> rule = strategy.comparator();
        for (Process p : List.of(q1, q2, testing)) {
            p.setDiscipline(rule);
        }

        create.setNextElement(q1);
        q1.addRoute(new Route(programming, j -> programmingBlocked()));
        programming.setNextElement(q2);
        q2.addRoute(new Route(debugging, j -> debuggingBlocked()));
        debugging.setNextElement(testing);
        testing.setNextElement(exit);

        List<Element> elements = List.of(create, q2, q1, programming, debugging, testing, exit);
        model = new Model(elements);
        model.setConflictRule(rule);
    }

    private boolean programmingBlocked() {
        if (params.separateDebugger) {
            return programming.getOccupiedCount() >= params.programmers;
        }
        return programming.getOccupiedCount() + debugging.getOccupiedCount() >= params.programmers;
    }

    private boolean debuggingBlocked() {
        if (params.separateDebugger) {
            return debugging.getOccupiedCount() >= 1;
        }
        return programmingBlocked();
    }

    public void run(double timeModeling) {
        model.simulate(timeModeling);
        double t = model.getTcurr();
        for (Process p : List.of(q1, programming, q2, debugging, testing)) {
            stats.countUnfinished(p.jobsInside(), t);
        }
    }

    public record Snapshot(double lateShare, double meanLateness, double meanTimeInSystem) {
    }

    public Snapshot currentSnapshot() {
        double t = model.getTcurr();
        int overdue = 0;
        double overdueLateness = 0;
        int inside = 0;
        double insideTime = 0;
        for (Process p : List.of(q1, programming, q2, debugging, testing)) {
            for (Job j : p.jobsInside()) {
                inside++;
                insideTime += t - j.getCreateTime();
                double lateness = t - ((Order) j).getDueDate();
                if (lateness > 0) {
                    overdue++;
                    overdueLateness += lateness;
                }
            }
        }
        double lateShare = 0;
        double meanLateness = 0;
        int total = stats.getCompleted() + overdue;
        if (total > 0) {
            lateShare = (double) (stats.getLate() + overdue) / total;
            meanLateness = (stats.getSumLateness() + overdueLateness) / total;
        }
        double meanTime = 0;
        if (stats.getCompleted() + inside > 0) {
            meanTime = (stats.getSumTimeInSystem() + insideTime) / (stats.getCompleted() + inside);
        }
        return new Snapshot(lateShare, meanLateness, meanTime);
    }

    public int waitingForProgrammer() {
        return q1.jobsInside().size() + q2.jobsInside().size();
    }

    public double getProgrammerUtilization() {
        if (params.separateDebugger) {
            return programming.getUtilization();
        }
        return programming.getUtilization() + debugging.getUtilization();
    }

    public double getDebuggerUtilization() {
        return params.separateDebugger ? debugging.getUtilization() : 0;
    }

    public double getMachineUtilization() {
        return testing.getUtilization();
    }
}
