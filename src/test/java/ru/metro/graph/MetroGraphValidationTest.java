package ru.metro.graph;

import org.junit.jupiter.api.Test;
import ru.metro.exception.MetroDataException;
import ru.metro.model.Station;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MetroGraphValidationTest {

    private static final List<Station> STATIONS = List.of(
            new Station(0, "A", 1, "Линия 1", "#111111", 0, 0),
            new Station(1, "B", 1, "Линия 1", "#111111", 10, 0)
    );

    private static double[][] matrix(double ab, double ba) {
        return new double[][]{
                {0.0, ab},
                {ba, 0.0}
        };
    }

    @Test
    void validMatrixIsAccepted() {
        MetroGraph graph = new MetroGraph(STATIONS, matrix(3.0, 3.0));
        assertEquals(3.0, graph.getWeight(0, 1));
    }

    @Test
    void negativeWeightIsRejected() {
        assertThrows(MetroDataException.class, () -> new MetroGraph(STATIONS, matrix(3.0, -3.0)));
    }

    @Test
    void asymmetricMatrixIsRejected() {
        assertThrows(MetroDataException.class, () -> new MetroGraph(STATIONS, matrix(3.0, 4.0)));
    }

    @Test
    void nanWeightIsRejected() {
        assertThrows(MetroDataException.class, () -> new MetroGraph(STATIONS, matrix(Double.NaN, Double.NaN)));
    }

    @Test
    void wrongRowLengthIsRejected() {
        double[][] broken = {{0.0, 1.0}, {1.0}};
        assertThrows(MetroDataException.class, () -> new MetroGraph(STATIONS, broken));
    }

    @Test
    void emptyStationsAreRejected() {
        assertThrows(MetroDataException.class, () -> new MetroGraph(List.of(), new double[0][0]));
    }

    @Test
    void matrixIsCopiedAndCannotBeChangedOutside() {
        double[][] source = matrix(3.0, 3.0);
        MetroGraph graph = new MetroGraph(STATIONS, source);
        source[0][1] = 100.0;
        source[1][0] = 100.0;
        assertEquals(3.0, graph.getWeight(0, 1));
    }
}