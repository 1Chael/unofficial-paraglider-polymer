package dev.paragliderpolymer;

import java.util.concurrent.atomic.AtomicInteger;

/** Limits repeated exception logs during a failing connection. */
public final class ViaDiagnostics {
    private static final AtomicInteger REPORTS = new AtomicInteger();

    private ViaDiagnostics() {}

    public static void log(Throwable cause) {
        if (REPORTS.getAndIncrement() >= 3) return;
        if (cause == null) {
            ParagliderPolymer.LOGGER.warn("Via inventory remap failed without an underlying cause");
        } else {
            ParagliderPolymer.LOGGER.warn("Via 26.2 to 26.3 inventory remap cause", cause);
        }
    }
}
