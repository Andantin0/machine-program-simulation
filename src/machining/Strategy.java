package machining;

import core.Job;

import java.util.Comparator;

public enum Strategy {
    FIFO("FIFO (базова, у порядку надходження)", null),
    SPT("π₁: найменший загальний час обробки", Comparator.comparingDouble(o -> o.getTotalTime())),
    LPT("π₂: найбільший загальний час обробки", Comparator.comparingDouble(o -> -o.getTotalTime())),
    SRPT("π₃: найменший загальний час, що залишився", Comparator.comparingDouble(Order::getRemainingTime)),
    EDD("π₄: найближчий директивний термін", Comparator.comparingDouble(Order::getDueDate));

    private final String description;
    private final Comparator<Job> comparator;

    Strategy(String description, Comparator<Order> rule) {
        this.description = description;
        Comparator<Order> full;
        if (rule == null) {
            full = Comparator.comparingDouble(Order::getCreateTime);
        } else {
            full = rule.thenComparingDouble(Order::getCreateTime);
        }
        this.comparator = (a, b) -> full.compare((Order) a, (Order) b);
    }

    public Comparator<Job> comparator() {
        return comparator;
    }

    public String getDescription() {
        return description;
    }
}
