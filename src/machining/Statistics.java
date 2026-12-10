package machining;

public final class Statistics {
    private Statistics() {
    }

    public static double mean(double[] x) {
        double s = 0;
        for (double v : x) {
            s += v;
        }
        return s / x.length;
    }

    public static double std(double[] x) {
        double m = mean(x);
        double s = 0;
        for (double v : x) {
            s += (v - m) * (v - m);
        }
        return Math.sqrt(s / (x.length - 1));
    }

    public static int runsNeeded(double sigma, double eps) {
        return (int) Math.ceil(20 * (sigma / eps) * (sigma / eps));
    }

    public record Anova(double dFactor, double dResidual, double f, double fCritical, int k1, int k2) {
        public boolean significant() {
            return f > fCritical;
        }
    }

    public static Anova anova(double[][] y) {
        int q = y.length;
        int p = y[0].length;
        double[] levelMean = new double[q];
        double total = 0;
        for (int j = 0; j < q; j++) {
            levelMean[j] = mean(y[j]);
            total += levelMean[j];
        }
        double grandMean = total / q;
        double sFactor = 0;
        double sResidual = 0;
        for (int j = 0; j < q; j++) {
            sFactor += p * (levelMean[j] - grandMean) * (levelMean[j] - grandMean);
            for (int s = 0; s < p; s++) {
                sResidual += (y[j][s] - levelMean[j]) * (y[j][s] - levelMean[j]);
            }
        }
        int k1 = q - 1;
        int k2 = q * (p - 1);
        double dFactor = sFactor / k1;
        double dResidual = sResidual / k2;
        return new Anova(dFactor, dResidual, dFactor / dResidual, fCritical(0.05, k1, k2), k1, k2);
    }

    public static double fCritical(double alpha, int k1, int k2) {
        double lo = 0;
        double hi = 1;
        while (fCdf(hi, k1, k2) < 1 - alpha) {
            hi *= 2;
        }
        for (int i = 0; i < 200; i++) {
            double mid = (lo + hi) / 2;
            if (fCdf(mid, k1, k2) < 1 - alpha) {
                lo = mid;
            } else {
                hi = mid;
            }
        }
        return (lo + hi) / 2;
    }

    static double fCdf(double x, int k1, int k2) {
        if (x <= 0) {
            return 0;
        }
        return betaRegularized(k1 * x / (k1 * x + k2), k1 / 2.0, k2 / 2.0);
    }

    static double betaRegularized(double x, double a, double b) {
        if (x <= 0) {
            return 0;
        }
        if (x >= 1) {
            return 1;
        }
        double lnFront = logGamma(a + b) - logGamma(a) - logGamma(b) + a * Math.log(x) + b * Math.log(1 - x);
        if (x < (a + 1) / (a + b + 2)) {
            return Math.exp(lnFront) * betaContinuedFraction(x, a, b) / a;
        }
        return 1 - Math.exp(lnFront) * betaContinuedFraction(1 - x, b, a) / b;
    }

    static double betaContinuedFraction(double x, double a, double b) {
        double tiny = 1e-300;
        double c = 1;
        double d = 1 - (a + b) * x / (a + 1);
        if (Math.abs(d) < tiny) {
            d = tiny;
        }
        d = 1 / d;
        double h = d;
        for (int m = 1; m <= 500; m++) {
            int m2 = 2 * m;
            double aa = m * (b - m) * x / ((a + m2 - 1) * (a + m2));
            d = 1 + aa * d;
            if (Math.abs(d) < tiny) {
                d = tiny;
            }
            c = 1 + aa / c;
            if (Math.abs(c) < tiny) {
                c = tiny;
            }
            d = 1 / d;
            h *= d * c;
            aa = -(a + m) * (a + b + m) * x / ((a + m2) * (a + m2 + 1));
            d = 1 + aa * d;
            if (Math.abs(d) < tiny) {
                d = tiny;
            }
            c = 1 + aa / c;
            if (Math.abs(c) < tiny) {
                c = tiny;
            }
            d = 1 / d;
            double del = d * c;
            h *= del;
            if (Math.abs(del - 1) < 1e-12) {
                break;
            }
        }
        return h;
    }

    static double logGamma(double x) {
        double[] c = {76.18009172947146, -86.50532032941677, 24.01409824083091,
                -1.231739572450155, 0.1208650973866179e-2, -0.5395239384953e-5};
        double y = x;
        double tmp = x + 5.5;
        tmp -= (x + 0.5) * Math.log(tmp);
        double ser = 1.000000000190015;
        for (double v : c) {
            ser += v / ++y;
        }
        return -tmp + Math.log(2.5066282746310005 * ser / x);
    }
}
