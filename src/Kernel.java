
public class Kernel {

    public static double w(double r, double h) {

        double value = 0;

        double q = r / h;

        double coef = 30 / (14 * Math.PI * h * h);

        if (q < 1) {
            value = 2 / 3.0 - q * q + q * q * q / 2.0;
        } else if (q < 2) {
            value = (2.0 - q) * (2.0 - q) * (2.0 - q) / 6.0;
        } else {
            value = 0;
        }
        value = coef * value;

        return value;

    }

    public static Vecteur gradW(double x, double y, double h) {

        Vecteur vXY = new Vecteur(x, y);
        double r = vXY.norme();
        double q = r / h;
        double dWijdq;
        double coef = 30.0 / (14.0 * Math.PI * h * h);
        if (q < 1) {
            dWijdq = coef * (-2 * q + 3 * q * q / 2.0);
        } else if (q < 2) {
            dWijdq = coef * (-(2 - q) * (2 - q) / 2.0);
        } else {
            dWijdq = 0;
        }

        Vecteur unitVector = vXY.normer().mult(1 / h);
        return unitVector.mult(dWijdq);
    }

    public static double laplW(double r, double h) {

        double dWijdq;
        double d2Wijdq2;

        double q = r / h;
        double coef = 30 / (14 * Math.PI * h * h);

        if (q < 1) {
            dWijdq = coef * (-2 * q + 3 * q * q / 2.0);
            d2Wijdq2 = coef * (-2 + 3 * q);
        } else if (q < 2) {
            dWijdq = coef * (-(2 - q) * (2 - q) / 2.0);
            d2Wijdq2 = coef * (2 - q);
        } else {
            dWijdq = 0;
            d2Wijdq2 = 0;
        }

        double laplacian = dWijdq * (2 / h) * d2Wijdq2 / (h * h);
        return laplacian;
    }
}
