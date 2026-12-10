package machining;

import core.FunRand;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class Verification {
    static final double TIME_MODELING = 100_000;
    static final long SEED = 12345;
    static final Strategy STRATEGY = Strategy.FIFO;

    public static void main(String[] args) throws IOException {
        stochasticScenarios();
        deterministicScenario1();
        deterministicScenario2();
    }

    record Scenario(String name, String change, Consumer<Params> modify) {
    }

    static void stochasticScenarios() throws IOException {
        List<Scenario> scenarios = new ArrayList<>();
        scenarios.add(new Scenario("0", "базові значення", p -> { }));
        scenarios.add(new Scenario("1", "інтервал надходження 100 → 200", p -> p.arrivalMean = 200));
        scenarios.add(new Scenario("2", "інтервал надходження 100 → 50", p -> p.arrivalMean = 50));
        scenarios.add(new Scenario("3", "розкид надходження 20 → 40", p -> p.arrivalDev = 40));
        scenarios.add(new Scenario("4", "розкид надходження 20 → 10", p -> p.arrivalDev = 10));
        scenarios.add(new Scenario("5", "програмування 90 → 180", p -> p.programmingMean = 180));
        scenarios.add(new Scenario("6", "програмування 90 → 45", p -> p.programmingMean = 45));
        scenarios.add(new Scenario("7", "налагодження 70 → 140", p -> p.debuggingMean = 140));
        scenarios.add(new Scenario("8", "налагодження 70 → 35", p -> p.debuggingMean = 35));
        scenarios.add(new Scenario("9", "випробування 60 → 120", p -> p.testingMean = 120));
        scenarios.add(new Scenario("10", "випробування 60 → 30", p -> p.testingMean = 30));
        scenarios.add(new Scenario("11", "додатковий час 40 → 80", p -> p.extraMean = 80));
        scenarios.add(new Scenario("12", "додатковий час 40 → 20", p -> p.extraMean = 20));
        scenarios.add(new Scenario("13", "кількість верстатів 1 → 2", p -> p.machines = 2));

        String[] header = {"№", "зміна", "Nвх", "N", "Nпрос", "чекають Q1", "чекають Q2", "чекають D3",
                "завант. прог.", "завант. D3", "частка зап.", "сер. запізн., хв", "макс. запізн., хв", "час у відділі, хв"};
        System.out.printf(Locale.US, "=== Верифікація: стохастичні сценарії (Tmod = %.0f хв, seed = %d, %s) ===%n",
                TIME_MODELING, SEED, STRATEGY);
        System.out.printf("%-3s | %-32s | %5s | %5s | %5s | %10s | %10s | %10s | %13s | %10s | %11s | %16s | %17s | %17s%n",
                (Object[]) header);

        Files.createDirectories(Path.of("results"));
        try (PrintWriter csv = new PrintWriter("results/verification.csv", "UTF-8")) {
            csv.println(String.join(";", header));

            List<Object[]> rows = ParallelRunner.map(scenarios.size(), i -> {
                Scenario s = scenarios.get(i);
                Params p = Params.base().copy();
                s.modify().accept(p);
                FunRand.setSeed(SEED);
                DepartmentModel m = new DepartmentModel(STRATEGY, p);
                m.run(TIME_MODELING);
                return new Object[]{s.name(), s.change(), m.create.getQuantity(), m.stats.getCompleted(),
                        m.stats.getUnfinishedOverdue(),
                        m.q1.getMeanWaiting(), m.q2.getMeanWaiting(), m.testing.getMeanWaiting(),
                        m.getProgrammerUtilization(), m.getMachineUtilization(), m.stats.getLateShare(),
                        m.stats.getMeanLateness(), m.stats.getMaxLateness(), m.stats.getMeanTimeInSystem()};
            });
            for (Object[] row : rows) {
                System.out.printf(Locale.US,
                        "%-3s | %-32s | %5d | %5d | %5d | %10.2f | %10.2f | %10.2f | %13.3f | %10.3f | %11.3f | %16.1f | %17.1f | %17.1f%n", row);
                csv.println(String.format(Locale.US, "%s;%s;%d;%d;%d;%.2f;%.2f;%.2f;%.3f;%.3f;%.3f;%.1f;%.1f;%.1f", row));
            }
        }
        System.out.println("Таблицю збережено у results/verification.csv\n");
    }

    static void deterministicScenario1() {
        Params p = Params.base().copy();
        p.deterministic = true;
        p.arrivalMean = 230;
        double tmod = 2299;

        System.out.println("=== Детермінований сценарій ДС1: інтервал 230, t₁ = 90, t₂ = 70, t₃ = 60, запас 40, Tmod = 2299 ===");
        DepartmentModel m = new DepartmentModel(STRATEGY, p);
        m.run(tmod);

        check("надійшло замовлень", m.create.getQuantity(), 10);
        check("виконано N", m.stats.getCompleted(), 10);
        check("із запізненням Nзап", m.stats.getLate(), 0);
        check("незавершено", m.stats.getUnfinished(), 0);
        check("максимальне запізнення, хв", m.stats.getMaxLateness(), 0);
        check("середній час у відділі, хв", m.stats.getMeanTimeInSystem(), 220);
        check("середнє очікування в Q1, хв", m.q1.getMeanWaitTime(), 0);
        check("завантаження програміста", m.getProgrammerUtilization(), 10 * 160 / 2299.0);
        check("завантаження верстата", m.getMachineUtilization(), 10 * 60 / 2299.0);
        System.out.println();
    }

    static void deterministicScenario2() {
        Params p = Params.base().copy();
        p.deterministic = true;
        double tmod = 990;

        System.out.println("=== Детермінований сценарій ДС2: інтервал 100, t₁ = 90, t₂ = 70, t₃ = 60, запас 40, Tmod = 990 ===");
        System.out.println("Протокол (0 – вільний, 1 – зайнятий, 2 – заблокований):");
        DepartmentModel m = new DepartmentModel(STRATEGY, p);
        m.model.setProtocolEvents(30);
        m.run(tmod);

        System.out.println();
        check("надійшло замовлень", m.create.getQuantity(), 10);
        check("виконано N", m.stats.getCompleted(), 5);
        check("із запізненням Nзап", m.stats.getLate(), 4);
        check("незавершено", m.stats.getUnfinished(), 5);
        check("незавершених прострочених Nпрос", m.stats.getUnfinishedOverdue(), 3);
        check("частка, що не вклалися в термін", m.stats.getLateShare(), 7.0 / 8);
        check("середнє запізнення, хв", m.stats.getMeanLateness(), 830.0 / 8);
        check("максимальне запізнення, хв", m.stats.getMaxLateness(), 230);
        check("середній час у відділі, хв", m.stats.getMeanTimeInSystem(), 315);
        check("завантаження програміста", m.getProgrammerUtilization(), 1.0);
        check("завантаження верстата", m.getMachineUtilization(), 330 / 990.0);
        System.out.println();
    }

    static void check(String name, double actual, double expected) {
        boolean ok = Math.abs(actual - expected) < 1e-6;
        System.out.printf(Locale.US, "  %-34s модель: %10.4f | вручну: %10.4f | %s%n",
                name, actual, expected, ok ? "збіг" : "НЕ ЗБІГАЄТЬСЯ");
    }
}
