package com.richardsenger.piratesnships.chart;

import com.richardsenger.piratesnships.chart.data.CellClass;
import com.richardsenger.piratesnships.chart.render.ChartRaster;
import com.richardsenger.piratesnships.chart.render.MapTileRaster;

/**
 * Readable names on the chart (work package CHART7): the ink and halo colours of a name come from the ground under
 * it. Dark ink with a cream halo wherever the dark ink reaches {@link #MIN_CONTRAST}, else cream ink with a dark
 * halo (or whichever pair contrasts more when neither does), so a new ground colour never leaves a name unreadable.
 * Pure: no world, no client classes.
 */
public final class ChartLabels {

    /** Dark label ink (the chart's ink). */
    public static final int DARK = ChartRaster.INK;
    /** Cream label ink. */
    public static final int CREAM = 0xFFF4E8C8;
    /** Smallest relative luminance ratio of a label ink against its ground (WCAG's AA for normal text). */
    public static final double MIN_CONTRAST = 4.5;

    /** The ink a name is written in and the halo drawn around it (ARGB); the halo is 0 when it is turned off. */
    public record Style(int ink, int halo) {
    }

    private ChartLabels() {
    }

    /** The style for a name over the opaque colour {@code ground}; {@code halo} false: the plain ink alone. */
    public static Style pick(int ground, boolean halo) {
        double dark = contrast(DARK, ground);
        double cream = contrast(CREAM, ground);
        boolean useDark = dark >= MIN_CONTRAST || cream < MIN_CONTRAST && dark >= cream;
        int ink = useDark ? DARK : CREAM;
        return new Style(ink, halo ? (useDark ? CREAM : DARK) : 0);
    }

    /** The opaque colour a chart cell of class {@code cls} shows over the parchment. */
    public static int ground(CellClass cls) {
        int argb = switch (cls) {
            case DEEP_WATER -> ChartRaster.DEEP;
            case SHALLOW_WATER -> ChartRaster.SHALLOW;
            case BEACH -> ChartRaster.BEACH;
            case LAND -> ChartRaster.LAND;
            case SNOW_ICE -> ChartRaster.SNOW;
            case UNKNOWN -> 0;
        };
        return argb == 0 ? MapTileRaster.PARCHMENT : MapTileRaster.over(argb, MapTileRaster.PARCHMENT);
    }

    /** WCAG contrast ratio of two opaque colours, 1 to 21. */
    public static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** Relative luminance of an RGB colour (alpha ignored). */
    public static double luminance(int argb) {
        return 0.2126 * channel(argb >> 16) + 0.7152 * channel(argb >> 8) + 0.0722 * channel(argb);
    }

    private static double channel(int v) {
        double c = (v & 0xFF) / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }
}
