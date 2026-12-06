package dev.darkblade.croppy.api.process;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Immutable representation of operating temperature bounds (in degrees Celsius)
 * extracted from process or phase condition expressions.
 *
 * @param minTemp      optional minimum temperature bound in °C (nullable)
 * @param minInclusive whether the minimum bound is inclusive ({@code >=}) rather than strict ({@code >})
 * @param maxTemp      optional maximum temperature bound in °C (nullable)
 * @param maxInclusive whether the maximum bound is inclusive ({@code <=}) rather than strict ({@code <})
 */
public record ThermalRange(
        Double minTemp,
        boolean minInclusive,
        Double maxTemp,
        boolean maxInclusive
) {

    public ThermalRange {
        if (minTemp == null && maxTemp == null) {
            throw new IllegalArgumentException("ThermalRange must specify at least a minimum or maximum bound");
        }
        if (minTemp != null && (minTemp.isNaN() || minTemp.isInfinite())) {
            throw new IllegalArgumentException("minTemp must be finite, got: " + minTemp);
        }
        if (maxTemp != null && (maxTemp.isNaN() || maxTemp.isInfinite())) {
            throw new IllegalArgumentException("maxTemp must be finite, got: " + maxTemp);
        }
    }

    public static ThermalRange atLeast(double minTemp) {
        return new ThermalRange(minTemp, true, null, false);
    }

    public static ThermalRange above(double minTemp) {
        return new ThermalRange(minTemp, false, null, false);
    }

    public static ThermalRange atMost(double maxTemp) {
        return new ThermalRange(null, false, maxTemp, true);
    }

    public static ThermalRange below(double maxTemp) {
        return new ThermalRange(null, false, maxTemp, false);
    }

    public static ThermalRange exact(double temp) {
        return new ThermalRange(temp, true, temp, true);
    }

    public static ThermalRange between(double minTemp, double maxTemp) {
        return new ThermalRange(minTemp, true, maxTemp, true);
    }

    public Optional<Double> getMinTemp() {
        return Optional.ofNullable(minTemp);
    }

    public Optional<Double> getMaxTemp() {
        return Optional.ofNullable(maxTemp);
    }

    /**
     * Intersects this thermal range with another, retaining the tighter lower and upper bounds.
     *
     * @param other the other thermal range
     * @return the merged thermal range
     */
    public ThermalRange merge(ThermalRange other) {
        Objects.requireNonNull(other, "other cannot be null");

        Double mergedMin;
        boolean mergedMinInc;
        if (this.minTemp == null) {
            mergedMin = other.minTemp;
            mergedMinInc = other.minInclusive;
        } else if (other.minTemp == null) {
            mergedMin = this.minTemp;
            mergedMinInc = this.minInclusive;
        } else {
            int cmp = Double.compare(this.minTemp, other.minTemp);
            if (cmp > 0) {
                mergedMin = this.minTemp;
                mergedMinInc = this.minInclusive;
            } else if (cmp < 0) {
                mergedMin = other.minTemp;
                mergedMinInc = other.minInclusive;
            } else {
                mergedMin = this.minTemp;
                mergedMinInc = this.minInclusive && other.minInclusive;
            }
        }

        Double mergedMax;
        boolean mergedMaxInc;
        if (this.maxTemp == null) {
            mergedMax = other.maxTemp;
            mergedMaxInc = other.maxInclusive;
        } else if (other.maxTemp == null) {
            mergedMax = this.maxTemp;
            mergedMaxInc = this.maxInclusive;
        } else {
            int cmp = Double.compare(this.maxTemp, other.maxTemp);
            if (cmp < 0) {
                mergedMax = this.maxTemp;
                mergedMaxInc = this.maxInclusive;
            } else if (cmp > 0) {
                mergedMax = other.maxTemp;
                mergedMaxInc = other.maxInclusive;
            } else {
                mergedMax = this.maxTemp;
                mergedMaxInc = this.maxInclusive && other.maxInclusive;
            }
        }

        return new ThermalRange(mergedMin, mergedMinInc, mergedMax, mergedMaxInc);
    }

    /**
     * Formats this thermal range into a compact human-readable string (e.g., {@code ">= 120°C"},
     * {@code "70°C - 85°C"}, {@code "<= 40°C"}, {@code "= 100°C"}).
     */
    public String format() {
        if (minTemp != null && maxTemp != null) {
            if (Double.compare(minTemp, maxTemp) == 0 && minInclusive && maxInclusive) {
                return "= " + formatTemperature(minTemp);
            }
            return formatTemperature(minTemp) + " - " + formatTemperature(maxTemp);
        }
        if (minTemp != null) {
            return (minInclusive ? ">= " : "> ") + formatTemperature(minTemp);
        }
        return (maxInclusive ? "<= " : "< ") + formatTemperature(maxTemp);
    }

    public static String formatTemperature(double temp) {
        if (Math.rint(temp) == temp) {
            return ((long) temp) + "°C";
        }
        return String.format(Locale.ROOT, "%.1f°C", temp);
    }
}
