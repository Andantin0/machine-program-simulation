package core;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class Model {
    private final List<Element> elements;
    private double tcurr = 0;
    private Comparator<Job> conflictRule;
    private int protocolEvents = 0;

    public Model(List<Element> elements) {
        this.elements = elements;
    }

    public void simulate(double timeModeling) {
        while (true) {
            double tnext = Double.MAX_VALUE;
            for (Element e : elements) {
                tnext = Math.min(tnext, e.getTnext());
            }
            double t = Math.min(tnext, timeModeling);

            double delta = t - tcurr;
            for (Element e : elements) {
                e.doStatistics(delta);
            }

            tcurr = t;
            for (Element e : elements) {
                e.setTcurr(tcurr);
            }
            if (tnext > timeModeling) {
                break;
            }

            processCurrentMoment();
            if (protocolEvents > 0) {
                printProtocol();
                protocolEvents--;
            }
        }
    }

    private void processCurrentMoment() {
        while (true) {
            boolean fired = false;
            for (Element e : elements) {
                if (e.getTnext() <= tcurr) {
                    e.outAct();
                    fired = true;
                }
            }
            if (fired) {
                continue;
            }
            Element winner = null;
            Job best = null;
            for (Element e : elements) {
                Job candidate = e.unblockCandidate();
                if (candidate != null && (winner == null
                        || (conflictRule != null && conflictRule.compare(candidate, best) < 0))) {
                    winner = e;
                    best = candidate;
                }
            }
            if (winner == null) {
                return;
            }
            winner.tryUnblock();
        }
    }

    private void printProtocol() {
        StringBuilder sb = new StringBuilder(String.format(Locale.US, "t = %8.2f |", tcurr));
        for (Element e : elements) {
            String info = e.stateInfo();
            if (!info.isEmpty()) {
                sb.append(' ').append(e.getName()).append(' ').append(info).append(" |");
            }
        }
        System.out.println(sb);
    }

    public void setConflictRule(Comparator<Job> conflictRule) {
        this.conflictRule = conflictRule;
    }

    public void setProtocolEvents(int protocolEvents) {
        this.protocolEvents = protocolEvents;
    }

    public double getTcurr() {
        return tcurr;
    }
}
