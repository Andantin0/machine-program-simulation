package core;

import java.util.Random;

public final class FunRand {
    private static final ThreadLocal<Random> RANDOM = ThreadLocal.withInitial(Random::new);

    private FunRand() {
    }

    public static void setSeed(long seed) {
        RANDOM.set(new Random(seed));
    }

    public static double exp(double mean) {
        double a = 0;
        while (a == 0) {
            a = RANDOM.get().nextDouble();
        }
        return check(-mean * Math.log(a));
    }

    public static double unif(double mean, double dev) {
        return check(mean - dev + 2 * dev * RANDOM.get().nextDouble());
    }

    private static double check(double value) {
        if (value < 0) {
            throw new IllegalArgumentException("Згенеровано від'ємну затримку: " + value
                    + ". Перевірте параметри закону розподілу.");
        }
        return value;
    }
}
