package de.hsbo.kommonitor.datamanagement.spatialaccess.boundary.suite;

import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.io.WKTReader;

import static org.junit.jupiter.api.Assertions.*;

/** Runs without the assignment service. Negative controls validate discriminating test shapes, not product behavior. */
class BoundaryOracleTest {
    private Geometry shape(String wkt) throws Exception { return new WKTReader().read(wkt); }

    @Test void sharedBoundaryRequiresCoversInsteadOfContains() throws Exception {
        var left = shape("POLYGON((7 51,7.1 51,7.1 51.1,7 51.1,7 51))");
        var right = shape("POLYGON((7.1 51,7.2 51,7.2 51.1,7.1 51.1,7.1 51))");
        var border = shape("POLYGON((7.09 51.02,7.11 51.02,7.11 51.04,7.09 51.04,7.09 51.02))");
        var point = border.getInteriorPoint();
        assertEquals(7.1, point.getX(), 0.0);
        assertTrue(left.covers(point)); assertTrue(right.covers(point));
        assertFalse(left.contains(point)); assertFalse(right.contains(point));
    }

    @Test void concaveShapeRejectsCentroidShortcut() throws Exception {
        var left = shape("POLYGON((7 51,7.1 51,7.1 51.2,7 51.2,7 51))");
        var target = shape("POLYGON((7.08 51.02,7.18 51.02,7.18 51.04,7.10 51.04,7.10 51.08,7.18 51.08,7.18 51.10,7.08 51.10,7.08 51.02))");
        assertTrue(left.covers(target.getInteriorPoint()));
        assertFalse(left.covers(target.getCentroid()));
    }

    @Test void crossingShapeRejectsIntersectionOrWholePolygonShortcut() throws Exception {
        var left = shape("POLYGON((7 51,7.1 51,7.1 51.2,7 51.2,7 51))");
        var target = shape("POLYGON((7.09 51.02,7.13 51.02,7.13 51.04,7.09 51.04,7.09 51.02))");
        assertTrue(left.intersects(target));
        assertFalse(left.covers(target));
        assertFalse(left.covers(target.getInteriorPoint()));
    }
}
