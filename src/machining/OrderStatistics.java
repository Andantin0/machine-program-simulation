package machining;

import core.Job;

import java.util.List;

public class OrderStatistics {
    private int completed = 0;
    private int late = 0;
    private double sumLateness = 0;
    private double sumTimeInSystem = 0;
    private double maxLateness = 0;

    private int unfinished = 0;
    private int unfinishedOverdue = 0;
    private double sumUnfinishedLateness = 0;
    private double sumUnfinishedTime = 0;

    public void onExit(Job job, double time) {
        Order o = (Order) job;
        completed++;
        sumTimeInSystem += time - o.getCreateTime();
        double lateness = time - o.getDueDate();
        if (lateness > 0) {
            late++;
            sumLateness += lateness;
            maxLateness = Math.max(maxLateness, lateness);
        }
    }

    public void countUnfinished(List<Job> jobs, double time) {
        for (Job j : jobs) {
            unfinished++;
            sumUnfinishedTime += time - j.getCreateTime();
            double lateness = time - ((Order) j).getDueDate();
            if (lateness > 0) {
                unfinishedOverdue++;
                sumUnfinishedLateness += lateness;
                maxLateness = Math.max(maxLateness, lateness);
            }
        }
    }

    public int getCompleted() {
        return completed;
    }

    public int getLate() {
        return late;
    }

    public double getSumLateness() {
        return sumLateness;
    }

    public double getSumTimeInSystem() {
        return sumTimeInSystem;
    }

    public int getUnfinished() {
        return unfinished;
    }

    public int getUnfinishedOverdue() {
        return unfinishedOverdue;
    }

    public double getLateShare() {
        int total = completed + unfinishedOverdue;
        if (total > 0) {
            return (double) (late + unfinishedOverdue) / total;
        }
        return 0;
    }

    public double getMeanLateness() {
        int total = completed + unfinishedOverdue;
        if (total > 0) {
            return (sumLateness + sumUnfinishedLateness) / total;
        }
        return 0;
    }

    public double getMeanTimeInSystem() {
        int total = completed + unfinished;
        if (total > 0) {
            return (sumTimeInSystem + sumUnfinishedTime) / total;
        }
        return 0;
    }

    public double getMaxLateness() {
        return maxLateness;
    }
}
