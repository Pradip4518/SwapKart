package com.swapkart;

import com.swapkart.util.GeoUtils;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class GeoUtilsTest {

    @Test
    void calculatesReasonableDistanceBetweenBengaluruNeighborhoods() {
        // Indiranagar to Koramangala (~5 km)
        Double dist = GeoUtils.calculateDistanceKm(12.9784, 77.6408, 12.9352, 77.6245);
        assertThat(dist).isBetween(4.0, 6.5);
    }

    @Test
    void approximatesCoordinatesForPrivacy() {
        Double approx = GeoUtils.approximateCoordinate(12.978456);
        assertThat(approx).isEqualTo(12.98);
    }

    @Test
    void handlesNullCoordinatesSafely() {
        assertThat(GeoUtils.calculateDistanceKm(null, 77.0, 12.0, 77.0)).isNull();
        assertThat(GeoUtils.approximateCoordinate(null)).isNull();
    }
}
