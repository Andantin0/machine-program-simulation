package machining;

import core.FunRand;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class Experiments {
    static final double DAY = 480;
    static final double TIME_MODELING = 10 * DAY;
    static final long BASE_SEED = 1000;

    static final int TRANSIENT_RUNS = 5;
    static final int TRANSIENT_DAYS = 60;

    static final int PILOT_RUNS = 30;
    static final double RELATIVE_EPS = 0.05;

    static final List<Strategy> TASK_STRATEGIES = List.of(Strategy.SPT, Strategy.LPT, Strategy.SRPT, Strategy.EDD);

    static final String[] CRITERIA = {"частка зап.", "сер. запізн., хв", "час у відділі, хв",
            "завант. програміста", "завант. верстата", "виконано N", "макс. запізн., хв"};

    static final boolean[] SMALLER_IS_BETTER = {true, true, true, false, false, false, true};

    static final String EXTRA = "Nпрос";

    public static void main(String[] args) throws IOException {
        Files.createDirectories(Path.of("results"));
        transientStudy();
        int p = runsCount();
        compareStrategies(p);
    }

    static double[] criteria(DepartmentModel m) {
        return new double[]{m.stats.getLateShare(), m.stats.getMeanLateness(), m.stats.getMeanTimeInSystem(),
                m.getProgrammerUtilization(), m.getMachineUtilization(), m.stats.getCompleted(),
                m.stats.getMaxLateness(), m.stats.getUnfinishedOverdue()};
    }

    static double[] runOnce(Strategy strategy, int r) {
        FunRand.setSeed(BASE_SEED + r);
        DepartmentModel m = new DepartmentModel(strategy);
        m.run(TIME_MODELING);
        return criteria(m);
    }

    static void transientStudy() throws IOException {
        System.out.printf("=== 1. Дослідження перехідного періоду: %d прогонів по %d днів (день = %.0f хв) ===%n",
                TRANSIENT_RUNS, TRANSIENT_DAYS, DAY);
        System.out.println("Для кожного відгуку: середнє за прогонами [розкид max − min між прогонами]");
        try (PrintWriter csv = new PrintWriter("results/transient.csv", "UTF-8")) {
            csv.println("стратегія;прогін;день;чекають програміста (сер.);частка зап.;сер. запізн., хв;час у відділі, хв;виконано за день");
            Strategy[] all = Strategy.values();

            List<double[][]> runs = ParallelRunner.map(all.length * TRANSIENT_RUNS,
                    i -> transientRun(all[i / TRANSIENT_RUNS], i % TRANSIENT_RUNS));
            for (int j = 0; j < all.length; j++) {
                Strategy strategy = all[j];
                double[][][] y = new double[5][TRANSIENT_RUNS][];
                for (int r = 0; r < TRANSIENT_RUNS; r++) {
                    double[][] run = runs.get(j * TRANSIENT_RUNS + r);
                    for (int k = 0; k < 5; k++) {
                        y[k][r] = run[k];
                    }
                    for (int d = 0; d < TRANSIENT_DAYS; d++) {
                        csv.println(String.format(Locale.US, "%s;%d;%d;%.3f;%.4f;%.1f;%.1f;%.3f", strategy, r + 1, d + 1,
                                y[0][r][d], y[1][r][d], y[2][r][d], y[3][r][d], y[4][r][d]));
                    }
                }
                System.out.println("--- " + strategy);
                System.out.printf("%-5s | %-22s | %-20s | %-24s | %-24s | %-20s%n", "день",
                        "чекають програміста", "частка зап.", "сер. запізн., хв", "час у відділі, хв", "виконано за день");
                for (int d : new int[]{5, 10, 20, 30, 40, 60}) {
                    System.out.printf("%-5d | %-22s | %-20s | %-24s | %-24s | %-20s%n", d,
                            cell(y[0], d - 1, "%.2f"), cell(y[1], d - 1, "%.3f"), cell(y[2], d - 1, "%.1f"),
                            cell(y[3], d - 1, "%.1f"), cell(y[4], d - 1, "%.2f"));
                }
            }
        }
        System.out.println("Дані для графіків: results/transient.csv\n");
    }

    static double[][] transientRun(Strategy strategy, int r) {
        double[][] y = new double[5][TRANSIENT_DAYS];
        FunRand.setSeed(BASE_SEED + 500 + r);
        DepartmentModel m = new DepartmentModel(strategy);
        for (int d = 0; d < TRANSIENT_DAYS; d++) {
            m.model.simulate((d + 1) * DAY);
            y[0][d] = m.q1.getMeanWaiting() + m.q2.getMeanWaiting();
            DepartmentModel.Snapshot snap = m.currentSnapshot();
            y[1][d] = snap.lateShare();
            y[2][d] = snap.meanLateness();
            y[3][d] = snap.meanTimeInSystem();
            y[4][d] = m.stats.getCompleted() / (double) (d + 1);
        }
        return y;
    }

    static String cell(double[][] y, int d, String fmt) {
        double sum = 0;
        double min = Double.MAX_VALUE;
        double max = -Double.MAX_VALUE;
        for (double[] run : y) {
            sum += run[d];
            min = Math.min(min, run[d]);
            max = Math.max(max, run[d]);
        }
        return String.format(Locale.US, fmt + " [" + fmt + "]", sum / y.length, max - min);
    }

    static int runsCount() {
        System.out.printf(Locale.US, "=== 2. Кількість прогонів: %d пробних прогонів, Tmod = %.0f хв, ε = %.0f %% від середнього ===%n",
                PILOT_RUNS, TIME_MODELING, RELATIVE_EPS * 100);
        System.out.printf("%-5s | %-18s | %10s | %10s | %10s | %8s%n", "π", "критерій", "середнє", "σ", "ε", "p");
        int pMax = 0;
        Strategy[] all = Strategy.values();

        List<double[]> pilot = ParallelRunner.map(all.length * PILOT_RUNS,
                i -> runOnce(all[i / PILOT_RUNS], 10_000 + i % PILOT_RUNS));
        for (int j = 0; j < all.length; j++) {
            Strategy strategy = all[j];
            double[][] values = new double[CRITERIA.length][PILOT_RUNS];
            for (int r = 0; r < PILOT_RUNS; r++) {
                double[] c = pilot.get(j * PILOT_RUNS + r);
                for (int k = 0; k < CRITERIA.length; k++) {
                    values[k][r] = c[k];
                }
            }
            for (int k = 0; k < CRITERIA.length; k++) {
                double mean = Statistics.mean(values[k]);
                double sigma = Statistics.std(values[k]);
                double eps = RELATIVE_EPS * mean;
                int p = Statistics.runsNeeded(sigma, eps);
                pMax = Math.max(pMax, p);
                System.out.printf(Locale.US, "%-5s | %-18s | %10.3f | %10.3f | %10.3f | %8d%n",
                        strategy, CRITERIA[k], mean, sigma, eps, p);
            }
        }
        System.out.println("Прийнята кількість прогонів p = " + pMax + "\n");
        return pMax;
    }

    static void compareStrategies(int p) throws IOException {
        System.out.printf(Locale.US, "=== 3. Порівняння стратегій: Tmod = %.0f хв, p = %d прогонів ===%n", TIME_MODELING, p);
        Strategy[] all = Strategy.values();
        int q = CRITERIA.length;
        double[][][] y = new double[q + 1][all.length][p];

        List<double[]> results = ParallelRunner.map(all.length * p, i -> runOnce(all[i / p], i % p));
        try (PrintWriter csv = new PrintWriter("results/strategies.csv", "UTF-8")) {
            csv.println("стратегія;прогін;" + String.join(";", CRITERIA) + ";" + EXTRA);
            for (int j = 0; j < all.length; j++) {
                for (int r = 0; r < p; r++) {
                    double[] c = results.get(j * p + r);
                    StringBuilder line = new StringBuilder(all[j] + ";" + (r + 1));
                    for (int k = 0; k <= q; k++) {
                        y[k][j][r] = c[k];
                        line.append(String.format(Locale.US, ";%.4f", c[k]));
                    }
                    csv.println(line);
                }
            }
        }

        System.out.println("Середнє значення (σ) за p прогонами:");
        System.out.printf("%-20s", "критерій");
        for (Strategy s : all) {
            System.out.printf(" | %-18s", s);
        }
        System.out.println();
        for (int k = 0; k <= q; k++) {
            String name;
            if (k < q) {
                name = CRITERIA[k];
            } else {
                name = EXTRA + " (довідково)";
            }
            System.out.printf("%-20s", name);
            for (int j = 0; j < all.length; j++) {
                System.out.printf(Locale.US, " | %-18s", format(Statistics.mean(y[k][j]), Statistics.std(y[k][j])));
            }
            System.out.println();
        }

        System.out.println("\nДисперсійний аналіз (фактор – стратегія π₁…π₄, α = 0,05):");
        System.out.printf("%-20s | %14s | %14s | %10s | %8s | %-10s | %s%n",
                "критерій", "dфакт", "dзалиш", "F", "Fкр", "k1, k2", "вплив");
        for (int k = 0; k < q; k++) {
            double[][] levels = new double[TASK_STRATEGIES.size()][];
            for (int j = 0; j < TASK_STRATEGIES.size(); j++) {
                levels[j] = y[k][TASK_STRATEGIES.get(j).ordinal()];
            }
            Statistics.Anova a = Statistics.anova(levels);
            System.out.printf(Locale.US, "%-20s | %14.6f | %14.6f | %10.2f | %8.3f | %-10s | %s%n",
                    CRITERIA[k], a.dFactor(), a.dResidual(), a.f(), a.fCritical(), a.k1() + ", " + a.k2(),
                    a.significant() ? "значимий" : "не значимий");
        }

        System.out.println("\nНайкраща і друга стратегії за кожним критерієм (попарний дисперсійний аналіз):");
        for (int k = 0; k < q; k++) {
            if (allEqual(y[k])) {
                System.out.printf(Locale.US, "%-20s | однакове для всіх стратегій у кожному прогоні (%.3f) – порядок вибору на нього не впливає%n",
                        CRITERIA[k], Statistics.mean(y[k][0]));
                continue;
            }
            Strategy best = null;
            Strategy second = null;
            for (Strategy s : TASK_STRATEGIES) {
                if (best == null || better(y[k][s.ordinal()], y[k][best.ordinal()], SMALLER_IS_BETTER[k])) {
                    second = best;
                    best = s;
                } else if (second == null || better(y[k][s.ordinal()], y[k][second.ordinal()], SMALLER_IS_BETTER[k])) {
                    second = s;
                }
            }
            Statistics.Anova a = Statistics.anova(new double[][]{y[k][best.ordinal()], y[k][second.ordinal()]});
            String direction;
            if (SMALLER_IS_BETTER[k]) {
                direction = "менше";
            } else {
                direction = "більше";
            }
            System.out.printf(Locale.US, "%-20s (краще %-6s) | найкраща %-4s (%.3f), друга %-4s (%.3f) | F = %.2f, Fкр = %.3f | різниця %s%n",
                    CRITERIA[k], direction, best, Statistics.mean(y[k][best.ordinal()]), second,
                    Statistics.mean(y[k][second.ordinal()]), a.f(), a.fCritical(),
                    a.significant() ? "значима" : "не значима");
        }
        System.out.println("\nЗначення кожного прогону: results/strategies.csv");
    }

    static String format(double mean, double sigma) {
        if (Math.abs(mean) < 10) {
            return String.format(Locale.US, "%.3f (%.3f)", mean, sigma);
        }
        return String.format(Locale.US, "%.1f (%.1f)", mean, sigma);
    }

    static boolean allEqual(double[][] values) {
        for (double[] level : values) {
            for (int r = 0; r < level.length; r++) {
                if (Math.abs(level[r] - values[0][r]) > 1e-9) {
                    return false;
                }
            }
        }
        return true;
    }

    static boolean better(double[] a, double[] b, boolean smallerIsBetter) {
        if (smallerIsBetter) {
            return Statistics.mean(a) < Statistics.mean(b);
        }
        return Statistics.mean(a) > Statistics.mean(b);
    }
}
