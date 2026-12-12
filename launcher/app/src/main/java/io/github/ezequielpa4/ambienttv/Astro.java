package io.github.ezequielpa4.ambienttv;

import java.util.Calendar;
import java.util.TimeZone;

/**
 * Luna para la ubicación configurada, sin Internet: fase, % iluminado, próxima luna llena y salida/puesta.
 * Fórmulas de baja precisión (Meeus / Schlyter): error de pocos minutos, de sobra para un widget.
 */
final class Astro {

    /** Ubicación del observador (config.xml → MainActivity/ArtDream llaman a setLocation). */
    static double LAT = -31.4135, LON = -64.1811;

    static void setLocation(double lat, double lon) {
        LAT = lat;
        LON = lon;
    }

    static boolean southern() {
        return LAT < 0;
    }
    private static final double RAD = Math.PI / 180.0;

    static final class Moon {
        double illumination;   // 0..1
        boolean waxing;
        String phaseName;
        long nextFull;         // epoch ms
        long rise = -1, set = -1;   // epoch ms o -1
    }

    private Astro() {
    }

    private static double days(long ms) {           // días desde J2000.0
        return ms / 86_400_000.0 + 2440587.5 - 2451545.0;
    }

    private static double norm(double a) {
        a %= 360.0;
        return a < 0 ? a + 360.0 : a;
    }

    /** Longitud y latitud eclípticas de la Luna, distancia (km). */
    private static double[] moonEcl(double d) {
        double L = 218.316 + 13.176396 * d, M = 134.963 + 13.064993 * d, F = 93.272 + 13.229350 * d;
        double D = 297.850 + 12.190749 * d;
        double Ms = 357.529 + 0.98560028 * d;   // anomalía media del Sol
        double lon = L + 6.289 * s(M) + 1.274 * s(2 * D - M) + 0.658 * s(2 * D) + 0.214 * s(2 * M) - 0.186 * s(Ms)
                - 0.114 * s(2 * F) + 0.059 * s(2 * D - 2 * M) + 0.057 * s(2 * D - Ms - M) + 0.053 * s(2 * D + M)
                + 0.046 * s(2 * D - Ms) + 0.041 * s(M - Ms) - 0.035 * s(D) - 0.031 * s(M + Ms);
        double lat = 5.128 * Math.sin(F * RAD);
        double dist = 385001 - 20905 * Math.cos(M * RAD);
        return new double[]{norm(lon), lat, dist};
    }

    private static double s(double deg) {
        return Math.sin(deg * RAD);
    }

    private static double sunLon(double d) {
        double g = 357.529 + 0.98560028 * d, q = 280.459 + 0.98564736 * d;
        return norm(q + 1.915 * Math.sin(g * RAD) + 0.020 * Math.sin(2 * g * RAD));
    }

    /** Elongación Luna-Sol en grados (0 = nueva, 180 = llena). */
    private static double elongation(long ms) {
        double d = days(ms);
        return norm(moonEcl(d)[0] - sunLon(d));
    }

    /** Altura geocéntrica de la Luna sobre el horizonte local, en grados. */
    private static double moonAlt(long ms) {
        double d = days(ms);
        double[] m = moonEcl(d);
        double e = 23.4397 * RAD, lon = m[0] * RAD, lat = m[1] * RAD;
        double ra = Math.atan2(Math.sin(lon) * Math.cos(e) - Math.tan(lat) * Math.sin(e), Math.cos(lon));
        double dec = Math.asin(Math.sin(lat) * Math.cos(e) + Math.cos(lat) * Math.sin(e) * Math.sin(lon));
        double theta = norm(280.16 + 360.9856235 * d + LON) * RAD;
        double h = theta - ra, phi = LAT * RAD;
        return Math.asin(Math.sin(phi) * Math.sin(dec) + Math.cos(phi) * Math.cos(dec) * Math.cos(h)) / RAD;
    }

    static Moon moon(long now) {
        Moon m = new Moon();
        double el = elongation(now);
        m.illumination = (1 - Math.cos(el * RAD)) / 2;
        m.waxing = el < 180;
        if (el < 12 || el > 348) m.phaseName = "Luna nueva";
        else if (el < 80) m.phaseName = "Creciente";
        else if (el < 100) m.phaseName = "Cuarto creciente";
        else if (el < 168) m.phaseName = "Gibosa creciente";
        else if (el < 192) m.phaseName = "Luna llena";
        else if (el < 260) m.phaseName = "Gibosa menguante";
        else if (el < 280) m.phaseName = "Cuarto menguante";
        else m.phaseName = "Menguante";

        // Próxima luna llena: avanzar de a 6 h hasta cruzar 180°, y afinar.
        long t = now;
        double prev = el;
        for (int i = 0; i < 140; i++) {
            long nt = t + 6 * 3_600_000L;
            double cur = elongation(nt);
            if (prev < 180 && cur >= 180) {
                long lo = t, hi = nt;
                for (int k = 0; k < 20; k++) {
                    long mid = (lo + hi) / 2;
                    if (elongation(mid) < 180) lo = mid; else hi = mid;
                }
                m.nextFull = hi;
                break;
            }
            prev = cur;
            t = nt;
        }

        // Salida/puesta: barrido de 10 min desde las 0 h de hoy (hora del dispositivo).
        Calendar c = Calendar.getInstance(TimeZone.getDefault());
        c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        long start = c.getTimeInMillis(), step = 10 * 60_000L;
        final double h0 = 0.125;   // altura estándar de la Luna (paralaje, semidiámetro, refracción)
        double a0 = moonAlt(start) - h0;
        for (long s = start; s < start + 36 * 3_600_000L; s += step) {
            double a1 = moonAlt(s + step) - h0;
            if (a0 < 0 && a1 >= 0 && m.rise < 0 && s < start + 24 * 3_600_000L) {
                m.rise = s + (long) (step * (-a0 / (a1 - a0)));
            } else if (a0 >= 0 && a1 < 0 && m.set < 0 && (m.rise >= 0 ? s > m.rise : s < start + 24 * 3_600_000L)) {
                m.set = s + (long) (step * (a0 / (a0 - a1)));
            }
            if (m.rise >= 0 && m.set > m.rise) break;
            a0 = a1;
        }
        return m;
    }
}
