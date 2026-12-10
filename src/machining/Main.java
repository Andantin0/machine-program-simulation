package machining;

import core.FunRand;
import core.Process;

import java.util.List;
import java.util.Locale;

public class Main {
    static final double TIME_MODELING = 4800;
    static final int RUNS = 100;
    static final long BASE_SEED = 12345;
    static final int PROTOCOL_EVENTS = 20;

    public static void main(String[] args) {
        demoRun(Strategy.FIFO);
        compareStrategies();
    }

    static void demoRun(Strategy strategy) {
        System.out.println("=== Демонстраційний прогін, стратегія " + strategy + " ===");
        System.out.println("Протокол (стан пристрою: 0 – вільний, 1 – зайнятий, 2 – заблокований):");
        FunRand.setSeed(BASE_SEED);
        DepartmentModel m = new DepartmentModel(strategy);
        m.model.setProtocolEvents(PROTOCOL_EVENTS);
        m.run(TIME_MODELING);

        System.out.printf(Locale.US, "%nРезультати за %.0f хв (надійшло %d замовлень):%n",
                TIME_MODELING, m.create.getQuantity());
        System.out.printf("%-4s | %-28s | %12s | %16s | %12s%n",
                "СМО", "", "сер. чекають", "сер. очікування", "завантаження");
        printProcess(m.q1, "очікування програмування");
        printProcess(m.programming, "програмування");
        printProcess(m.q2, "очікування налагодження");
        printProcess(m.debugging, "налагодження і запис");
        printProcess(m.testing, "випробування на верстаті");
        System.out.printf(Locale.US, "Завантаження програміста (D1 + D2): %.3f; завантаження верстата: %.3f%n",
                m.getProgrammerUtilization(), m.getMachineUtilization());

        OrderStatistics st = m.stats;
        System.out.printf(Locale.US, "Виконано N = %d, із них із запізненням Nзап = %d%n", st.getCompleted(), st.getLate());
        System.out.printf("Незавершено: %d, з них уже прострочені Nпрос = %d%n",
                st.getUnfinished(), st.getUnfinishedOverdue());
        System.out.printf(Locale.US, "Частка замовлень, що не вклалися в термін: %.3f%n", st.getLateShare());
        System.out.printf(Locale.US, "Середнє запізнення: %.1f хв; максимальне запізнення: %.1f хв%n",
                st.getMeanLateness(), st.getMaxLateness());
        System.out.printf(Locale.US, "Середній час у відділі (з незавершеними): %.1f хв%n%n", st.getMeanTimeInSystem());
    }

    static void printProcess(Process p, String title) {
        System.out.printf(Locale.US, "%-4s | %-28s | %12.2f | %13.1f хв | %12.3f%n",
                p.getName(), title, p.getMeanWaiting(), p.getMeanWaitTime(), p.getUtilization());
    }

    static void compareStrategies() {
        System.out.printf(Locale.US, "=== Порівняння стратегій: Tmod = %.0f хв, %d прогонів ===%n", TIME_MODELING, RUNS);
        System.out.printf("%-5s | %11s | %13s | %13s | %12s | %13s | %6s | %13s%n",
                "π", "частка зап.", "сер. запізн.", "час у відділі", "завант. прог.", "завант. верст.", "N", "макс. запізн.");
        for (Strategy strategy : Strategy.values()) {
            double[] sum = new double[7];
            for (int r = 0; r < RUNS; r++) {
                FunRand.setSeed(BASE_SEED + r);
                DepartmentModel m = new DepartmentModel(strategy);
                m.run(TIME_MODELING);
                double[] v = {m.stats.getLateShare(), m.stats.getMeanLateness(), m.stats.getMeanTimeInSystem(),
                        m.getProgrammerUtilization(), m.getMachineUtilization(), m.stats.getCompleted(),
                        m.stats.getMaxLateness()};
                for (int k = 0; k < v.length; k++) {
                    sum[k] += v[k] / RUNS;
                }
            }
            System.out.printf(Locale.US, "%-5s | %11.3f | %10.1f хв | %10.1f хв | %12.3f | %13.3f | %6.1f | %10.1f хв%n",
                    strategy, sum[0], sum[1], sum[2], sum[3], sum[4], sum[5], sum[6]);
        }
        System.out.println();
        for (Strategy s : List.of(Strategy.values())) {
            System.out.println(s + " – " + s.getDescription());
        }
    }
}
