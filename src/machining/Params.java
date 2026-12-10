package machining;

import core.FunRand;

public class Params {
    public double arrivalMean = 100;
    public double arrivalDev = 20;
    public double programmingMean = 90;
    public double debuggingMean = 70;
    public double testingMean = 60;
    public double extraMean = 40;
    public double extraDev = 10;
    public int machines = 1;
    public int programmers = 1;
    public boolean separateDebugger = false;
    public boolean deterministic = false;

    public static Params base() {
        return new Params();
    }

    public Params copy() {
        Params p = new Params();
        p.arrivalMean = arrivalMean;
        p.arrivalDev = arrivalDev;
        p.programmingMean = programmingMean;
        p.debuggingMean = debuggingMean;
        p.testingMean = testingMean;
        p.extraMean = extraMean;
        p.extraDev = extraDev;
        p.machines = machines;
        p.programmers = programmers;
        p.separateDebugger = separateDebugger;
        p.deterministic = deterministic;
        return p;
    }

    public double nextArrivalInterval() {
        if (deterministic) {
            return arrivalMean;
        }
        return FunRand.unif(arrivalMean, arrivalDev);
    }

    public double stageTime(double mean) {
        if (deterministic) {
            return mean;
        }
        return FunRand.exp(mean);
    }

    public double extraTime() {
        if (deterministic) {
            return extraMean;
        }
        return FunRand.unif(extraMean, extraDev);
    }
}
