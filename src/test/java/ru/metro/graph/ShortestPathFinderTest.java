package ru.metro.graph;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import ru.metro.exception.RouteNotFoundException;
import ru.metro.model.Route;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ShortestPathFinderTest {

    private static MetroGraph graph;
    private static ShortestPathFinder finder;

    @BeforeAll
    static void setUp() {
        graph = new MetroDataLoader().load("/stations.csv", "/edges.csv");
        finder = new ShortestPathFinder(graph);
    }

    private Route route(String from, String to) {
        int a = graph.findByName(from).orElseThrow().id();
        int b = graph.findByName(to).orElseThrow().id();
        return finder.findPath(a, b);
    }

    @Test
    void loadsAllStations() {
        assertEquals(75, graph.size());
    }

    @Test
    void routeOnSingleLine() {
        assertEquals(36.0, route("Рыбацкое", "Беговая").totalMinutes());
    }

    @Test
    void routeWithTransfer() {
        assertEquals(48.5, route("Девяткино", "Купчино").totalMinutes());
    }

    @Test
    void routeThroughTripleHub() {
        assertEquals(51.0, route("Парнас", "Шушары").totalMinutes());
    }

    @Test
    void sameStationGivesZero() {
        assertEquals(0.0, route("Лесная", "Лесная").totalMinutes());
    }

    @Test
    void unknownStationThrows() {
        assertThrows(RouteNotFoundException.class, () -> finder.findPath(0, 999));
    }
}