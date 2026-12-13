package ru.metro.graph;

import org.junit.jupiter.api.Test;
import ru.metro.exception.MetroDataException;
import ru.metro.model.Station;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;

/** Проверка обработки некорректных матриц смежности. */
class MetroGraphTest {

    private static final double INF = MetroGraph.NO_EDGE;

    private final List<Station> two = List.of(
            new Station(0, "A", 1, "L", "#000000", 0, 0),
            new Station(1, "B", 1, "L", "#000000", 0, 0));

    @Test
    void asymmetricMatrixThrows() {
        double[][] m = {{0, 1}, {2, 0}};
        assertThrows(MetroDataException.class, () -> new MetroGraph(two, m));
    }

    @Test
    void negativeWeightThrows() {
        double[][] m = {{0, -1}, {-1, 0}};
        assertThrows(MetroDataException.class, () -> new MetroGraph(two, m));
    }

    @Test
    void nanThrows() {
        double[][] m = {{0, Double.NaN}, {Double.NaN, 0}};
        assertThrows(MetroDataException.class, () -> new MetroGraph(two, m));
    }

    @Test
    void wrongRowCountThrows() {
        double[][] m = {{0, 1}};
        assertThrows(MetroDataException.class, () -> new MetroGraph(two, m));
    }

    @Test
    void raggedRowThrows() {
        double[][] m = {{0, 1}, {1}};
        assertThrows(MetroDataException.class, () -> new MetroGraph(two, m));
    }

    @Test
    void nullRowThrows() {
        double[][] m = {{0, 1}, null};
        assertThrows(MetroDataException.class, () -> new MetroGraph(two, m));
    }

    @Test
    void nonZeroDiagonalThrows() {
        double[][] m = {{1, INF}, {INF, 0}};
        assertThrows(MetroDataException.class, () -> new MetroGraph(two, m));
    }

    @Test
    void zeroWeightBetweenStationsThrows() {
        double[][] m = {{0, 0}, {0, 0}};
        assertThrows(MetroDataException.class, () -> new MetroGraph(two, m));
    }

    @Test
    void emptyStationsThrows() {
        assertThrows(MetroDataException.class, () -> new MetroGraph(List.of(), new double[0][0]));
    }
}