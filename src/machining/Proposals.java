package machining;

import core.FunRand;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

public class Proposals {
    static final int P = 1951;

    record Variant(String name, Consumer<Params> change) {
        Params params() {
            Params p = Params.base();
            change.accept(p);
            return p;
        }
    }

    static final List<Variant> VARIANTS = List.of(
            new Variant("базовий", p -> { }),
            new Variant("2 верстати", p -> p.machines = 2),
            new Variant("технік на налагодженні", p -> p.separateDebugger = true),
            new Variant("2 програмісти", p -> p.programmers = 2));

    public static void main(String[] args) throws IOException {
        Files.createDirectories(Path.of("results"));
        Strategy[] all = Strategy.values();
        int nv = VARIANTS.size();
        int ns = all.length;
        int nc = Experiments.CRITERIA.length;

        List<double[]> res = ParallelRunner.map(nv * ns * P, i -> {
            Variant v = VARIANTS.get(i / (ns * P));
            Strategy s = all[i / P % ns];
            return runOnce(v.params(), s, i % P);
        });

        double[][][][] y = new double[nv][ns][nc + 2][P];
        try (PrintWriter csv = new PrintWriter("results/proposals.csv", "UTF-8")) {
            StringBuilder h = new StringBuilder("варіант;стратегія;прогін");
            for (String c : Experiments.CRITERIA) {
                h.append(';').append(c);
            }
            csv.println(h.append(";Nпрос;завант. техніка"));
            for (int v = 0; v < nv; v++) {
                for (int s = 0; s < ns; s++) {
                    for (int r = 0; r < P; r++) {
                        double[] c = res.get((v * ns + s) * P + r);
                        StringBuilder b = new StringBuilder(VARIANTS.get(v).name() + ";" + all[s] + ";" + (r + 1));
                        for (int k = 0; k < c.length; k++) {
                            y[v][s][k][r] = c[k];
                            b.append(String.format(Locale.US, ";%.6f", c[k]));
                        }
                        csv.println(b);
                    }
                }
            }
        }

        System.out.printf("=== Пробні запуски пропозицій: Tmod = %.0f хв, p = %d ===%n", Experiments.TIME_MODELING, P);
        for (int v = 0; v < nv; v++) {
            System.out.println("--- " + VARIANTS.get(v).name());
            System.out.printf("%-20s", "критерій");
            for (Strategy s : all) {
                System.out.printf(" | %-16s", s);
            }
            System.out.println();
            for (int k = 0; k < nc + 2; k++) {
                String name = k < nc ? Experiments.CRITERIA[k] : (k == nc ? "Nпрос" : "завант. техніка");
                System.out.printf("%-20s", name);
                for (int s = 0; s < ns; s++) {
                    System.out.printf(" | %-16s", Experiments.format(Statistics.mean(y[v][s][k]), Statistics.std(y[v][s][k])));
                }
                System.out.println();
            }

            for (int k = 0; k < nc; k++) {
                if (k == 3) {
                    continue;
                }
                Strategy best = null;
                Strategy second = null;
                for (Strategy s : Experiments.TASK_STRATEGIES) {
                    double m = Statistics.mean(y[v][s.ordinal()][k]);
                    if (best == null || better(m, Statistics.mean(y[v][best.ordinal()][k]), k)) {
                        second = best;
                        best = s;
                    } else if (second == null || better(m, Statistics.mean(y[v][second.ordinal()][k]), k)) {
                        second = s;
                    }
                }
                Statistics.Anova a = Statistics.anova(new double[][]{y[v][best.ordinal()][k], y[v][second.ordinal()][k]});
                System.out.printf(Locale.US, "  %-20s найкраща %-4s, друга %-4s, F = %.2f, Fкр = %.3f, різниця %s%n",
                        Experiments.CRITERIA[k], best, second, a.f(), a.fCritical(), a.significant() ? "значима" : "не значима");
            }

            int need = 0;
            String worst = "";
            for (int s = 0; s < ns; s++) {
                for (int k = 0; k < nc; k++) {
                    double m = Statistics.mean(y[v][s][k]);
                    if (m == 0) {
                        continue;
                    }
                    int pk = Statistics.runsNeeded(Statistics.std(y[v][s][k]), Experiments.RELATIVE_EPS * m);
                    if (pk > need) {
                        need = pk;
                        worst = all[s] + ", " + Experiments.CRITERIA[k];
                    }
                }
            }
            System.out.printf("  потрібно прогонів (ε = 5 %%): %d (%s)%n", need, worst);
        }

        System.out.println("\n=== Зміна відносно базового варіанта для тієї самої стратегії: середнє ± півширина 95 % ДІ ===");
        for (int v = 1; v < nv; v++) {
            System.out.println("--- " + VARIANTS.get(v).name());
            for (int s = 0; s < ns; s++) {
                StringBuilder b = new StringBuilder(String.format("%-5s", all[s]));
                for (int k : new int[]{0, 1, 2, 5, 6}) {
                    double[] d = new double[P];
                    for (int r = 0; r < P; r++) {
                        d[r] = y[v][s][k][r] - y[0][s][k][r];
                    }
                    double half = 1.96 * Statistics.std(d) / Math.sqrt(P);
                    b.append(String.format(Locale.US, " | %s: %.4f ± %.4f", Experiments.CRITERIA[k], Statistics.mean(d), half));
                }
                System.out.println(b);
            }
        }

        transient60();
    }

    static double[] runOnce(Params params, Strategy s, int r) {
        FunRand.setSeed(Experiments.BASE_SEED + r);
        DepartmentModel m = new DepartmentModel(s, params);
        m.run(Experiments.TIME_MODELING);
        double[] c = Experiments.criteria(m);
        double[] out = new double[c.length + 1];
        System.arraycopy(c, 0, out, 0, c.length);
        out[c.length] = m.getDebuggerUtilization();
        return out;
    }

    static boolean better(double a, double b, int k) {
        return Experiments.SMALLER_IS_BETTER[k] ? a < b : a > b;
    }

    static void transient60() throws IOException {
        Strategy[] all = Strategy.values();
        int nv = VARIANTS.size();
        int ns = all.length;
        int runs = Experiments.TRANSIENT_RUNS;
        int days = Experiments.TRANSIENT_DAYS;
        List<double[][]> res = ParallelRunner.map(nv * ns * runs, i -> {
            Params params = VARIANTS.get(i / (ns * runs)).params();
            Strategy s = all[i / runs % ns];
            FunRand.setSeed(Experiments.BASE_SEED + 500 + i % runs);
            DepartmentModel m = new DepartmentModel(s, params);
            double[][] y = new double[2][days];
            for (int d = 0; d < days; d++) {
                m.model.simulate((d + 1) * Experiments.DAY);
                y[0][d] = m.q1.getMeanWaiting() + m.q2.getMeanWaiting();
                y[1][d] = m.currentSnapshot().meanLateness();
            }
            return y;
        });
        try (PrintWriter csv = new PrintWriter("results/proposals_transient.csv", "UTF-8")) {
            csv.println("варіант;стратегія;прогін;день;чекають у Q1 і Q2 (сер.);сер. запізн., хв");
            for (int i = 0; i < res.size(); i++) {
                double[][] y = res.get(i);
                for (int d = 0; d < days; d++) {
                    csv.println(String.format(Locale.US, "%s;%s;%d;%d;%.3f;%.1f", VARIANTS.get(i / (ns * runs)).name(),
                            all[i / runs % ns], i % runs + 1, d + 1, y[0][d], y[1][d]));
                }
            }
        }
        System.out.println("\nДані для графіків: results/proposals.csv, results/proposals_transient.csv");
    }
}
