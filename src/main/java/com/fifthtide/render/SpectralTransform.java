package com.fifthtide.render;

/** Unnormalised two-dimensional inverse FFT for spectral ocean fields. */
final class SpectralTransform {
    private SpectralTransform() {}

    static void inverse2D(double[] real, double[] imaginary, int size) {
        if (size < 2 || (size & (size - 1)) != 0 || real.length != size * size
                || imaginary.length != real.length || real == imaginary) {
            throw new IllegalArgumentException("Expected separate square, power-of-two complex fields");
        }
        double[] cosines = new double[size / 2], sines = new double[size / 2];
        for (int i = 0; i < size / 2; i++) {
            double angle = 2 * Math.PI * i / size;
            cosines[i] = Math.cos(angle);
            sines[i] = Math.sin(angle);
        }
        for (int y = 0; y < size; y++) inverse1D(real, imaginary, y * size, 1, size, cosines, sines);
        for (int x = 0; x < size; x++) inverse1D(real, imaginary, x, size, size, cosines, sines);
    }

    private static void inverse1D(double[] re, double[] im, int start, int stride, int n,
                                  double[] cosines, double[] sines) {
        int j = 0;
        for (int i = 1; i < n; i++) {
            int bit = n >>> 1;
            while ((j & bit) != 0) { j ^= bit; bit >>>= 1; }
            j ^= bit;
            if (i < j) {
                int a = start + i * stride, b = start + j * stride;
                double v = re[a]; re[a] = re[b]; re[b] = v;
                v = im[a]; im[a] = im[b]; im[b] = v;
            }
        }
        for (int width = 2; width <= n; width <<= 1) {
            for (int base = 0; base < n; base += width) {
                for (int k = 0; k < width / 2; k++) {
                    int root = k * (n / width);
                    double c = cosines[root], s = sines[root];
                    int a = start + (base + k) * stride;
                    int b = start + (base + k + width / 2) * stride;
                    double tr = re[b] * c - im[b] * s;
                    double ti = re[b] * s + im[b] * c;
                    re[b] = re[a] - tr; im[b] = im[a] - ti;
                    re[a] += tr; im[a] += ti;
                }
            }
        }
    }
}
