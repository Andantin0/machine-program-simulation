package core;

public abstract class Element {
    private final String name;
    protected double tnext = Double.MAX_VALUE;
    protected double tcurr = 0;
    protected int quantity = 0;

    protected Element(String name) {
        this.name = name;
    }

    public abstract void inAct(Job job);

    public void outAct() {
        quantity++;
    }

    public Job unblockCandidate() {
        return null;
    }

    public boolean tryUnblock() {
        return false;
    }

    public void doStatistics(double delta) {
    }

    public String stateInfo() {
        return "";
    }

    public double getTnext() {
        return tnext;
    }

    public void setTcurr(double tcurr) {
        this.tcurr = tcurr;
    }

    public String getName() {
        return name;
    }

    public int getQuantity() {
        return quantity;
    }
}
