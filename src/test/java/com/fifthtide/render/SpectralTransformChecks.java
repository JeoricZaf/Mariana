package com.fifthtide.render;

/** Deterministic numerical checks for the ocean's inverse spectral transform. */
public final class SpectralTransformChecks {
    public static void main(String[] args) {
        verify();
        System.out.println("SpectralTransformChecks passed");
    }

    public static void verify() {
        int n = 8;
        double[] re = new double[n*n], im = new double[n*n];
        for (int i = 0; i < re.length; i++) {
            re[i] = Math.sin(i * .37) + .1 * Math.cos(i * .17);
            im[i] = Math.cos(i * .29) - .2 * Math.sin(i * .07);
        }
        double[] expectedRe = new double[n*n], expectedIm = new double[n*n];
        // Unnormalised inverse DFT, matching Tidewater's IFFT convention.
        for (int z = 0; z < n; z++) for (int x = 0; x < n; x++) {
            for (int kz = 0; kz < n; kz++) for (int kx = 0; kx < n; kx++) {
                double a = 2 * Math.PI * (x*kx + z*kz) / n;
                double c = Math.cos(a), s = Math.sin(a);
                int k = kz*n+kx;
                expectedRe[z*n+x] += re[k]*c-im[k]*s;
                expectedIm[z*n+x] += re[k]*s+im[k]*c;
            }
        }
        SpectralTransform.inverse2D(re, im, n);
        for (int i = 0; i < re.length; i++) {
            if (Math.abs(re[i]-expectedRe[i]) > 1e-9 || Math.abs(im[i]-expectedIm[i]) > 1e-9)
                throw new AssertionError("inverse DFT mismatch at " + i);
        }
    }
}
