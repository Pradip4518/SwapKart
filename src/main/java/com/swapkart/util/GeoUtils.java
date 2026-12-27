package com.swapkart.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0088;

    private GeoUtils() {
    }

    /**
     * Computes straight-line distance in kilometres using the Haversine formula.
     */
    public static Double calculateDistanceKm(Double lat1, Double lon1, Double lat2, Double lon2) {
        if (lat1 == null || lon1 == null || lat2 == null || lon2 == null) {
            return null;
        }
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return BigDecimal.valueOf(EARTH_RADIUS_KM * c)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    /**
     * Rounds coordinates to ~1.1 km precision so exact private home addresses are never exposed publicly.
     */
    public static Double approximateCoordinate(Double coord) {
        if (coord == null) {
            return null;
        }
        return BigDecimal.valueOf(coord)
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    public static double[] boundingBox(double lat, double lon, double radiusKm) {
        double deltaLat = Math.toDegrees(radiusKm / EARTH_RADIUS_KM);
        double cosLat = Math.max(Math.cos(Math.toRadians(lat)), 0.0001);
        double deltaLon = Math.toDegrees(radiusKm / (EARTH_RADIUS_KM * cosLat));
        return new double[]{
                lat - deltaLat,
                lat + deltaLat,
                lon - deltaLon,
                lon + deltaLon
        };
    }

    public static boolean isValidCoordinate(Double lat, Double lon) {
        if (lat == null || lon == null) {
            return false;
        }
        return lat >= -90.0 && lat <= 90.0 && lon >= -180.0 && lon <= 180.0;
    }
}
