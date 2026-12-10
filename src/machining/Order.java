package machining;

import core.Job;

public class Order extends Job {
    private final double[] stageTime = new double[3];
    private final double totalTime;
    private final double dueDate;
    private int completedStages = 0;

    public Order(double arrivalTime, Params p) {
        super(arrivalTime);
        stageTime[0] = p.stageTime(p.programmingMean);
        stageTime[1] = p.stageTime(p.debuggingMean);
        stageTime[2] = p.stageTime(p.testingMean);
        totalTime = stageTime[0] + stageTime[1] + stageTime[2];
        dueDate = arrivalTime + totalTime + p.extraTime();
    }

    public void completeStage() {
        completedStages++;
    }

    public double getStageTime(int stage) {
        return stageTime[stage];
    }

    public double getRemainingTime() {
        double r = 0;
        for (int k = completedStages; k < stageTime.length; k++) {
            r += stageTime[k];
        }
        return r;
    }

    public double getTotalTime() {
        return totalTime;
    }

    public double getDueDate() {
        return dueDate;
    }
}
