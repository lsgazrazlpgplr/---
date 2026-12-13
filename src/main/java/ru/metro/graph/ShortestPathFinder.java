package ru.metro.graph;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.metro.exception.RouteNotFoundException;
import ru.metro.model.Route;
import ru.metro.model.Station;

import java.util.Arrays;
import java.util.LinkedList;

/** Поиск кратчайшего по времени пути алгоритмом Дейкстры на матрице смежности. */
public class ShortestPathFinder {

    /** Журнал событий поиска маршрута. */
    private static final Logger LOGGER = LogManager.getLogger(ShortestPathFinder.class);

    /** Признак отсутствия предыдущей станции в массиве prev. */
    private static final int NO_PREVIOUS = -1;

    /** Граф метро, в котором ищется маршрут. */
    private final MetroGraph graph;

    /**
     * Создаёт поисковик маршрутов для заданного графа.
     *
     * @param graph граф метро
     */
    public ShortestPathFinder(MetroGraph graph) {
        this.graph = graph;
    }

    /**
     * Находит маршрут между двумя станциями.
     *
     * @param from id станции отправления
     * @param to   id станции назначения
     * @return маршрут с общим временем
     * @throws RouteNotFoundException если станции неверны или пути нет
     */
    public Route findPath(int from, int to) {
        checkStation(from);
        checkStation(to);
        double[] dist = new double[graph.size()];
        int[] prev = new int[graph.size()];
        Arrays.fill(dist, MetroGraph.NO_EDGE);
        Arrays.fill(prev, NO_PREVIOUS);
        dist[from] = 0;
        runDijkstra(to, dist, prev);
        if (dist[to] == MetroGraph.NO_EDGE) {
            LOGGER.warn("Маршрут не найден: {} -> {}", from, to);
            throw new RouteNotFoundException("Маршрут не найден");
        }
        LOGGER.info("Маршрут {} -> {}: {} мин", from, to, dist[to]);
        return buildRoute(prev, dist[to], to);
    }

    /**
     * Выполняет основной цикл алгоритма Дейкстры.
     *
     * @param target номер целевой станции
     * @param dist   массив наилучших времён от старта
     * @param prev   массив предыдущих станций для восстановления пути
     */
    private void runDijkstra(int target, double[] dist, int[] prev) {
        boolean[] visited = new boolean[graph.size()];
        for (int step = 0; step < graph.size(); step++) {
            int current = selectNearest(dist, visited);
            if (current == NO_PREVIOUS || current == target) {
                return;
            }
            visited[current] = true;
            relaxNeighbors(current, dist, prev);
        }
    }

    /**
     * Выбирает непосещённую станцию с минимальным текущим временем.
     *
     * @param dist    массив времён от старта
     * @param visited отметки посещённых станций
     * @return номер станции или -1, если выбирать не из чего
     */
    private int selectNearest(double[] dist, boolean[] visited) {
        int best = NO_PREVIOUS;
        for (int v = 0; v < dist.length; v++) {
            boolean better = best == NO_PREVIOUS || dist[v] < dist[best];
            if (!visited[v] && dist[v] != MetroGraph.NO_EDGE && better) {
                best = v;
            }
        }
        return best;
    }

    /**
     * Обновляет времена соседей текущей станции, если найден более короткий путь.
     *
     * @param current номер текущей станции
     * @param dist    массив времён от старта
     * @param prev    массив предыдущих станций
     */
    private void relaxNeighbors(int current, double[] dist, int[] prev) {
        for (int next = 0; next < dist.length; next++) {
            if (!graph.hasEdge(current, next)) {
                continue;
            }
            double candidate = dist[current] + graph.getWeight(current, next);
            if (candidate < dist[next]) {
                dist[next] = candidate;
                prev[next] = current;
            }
        }
    }

    /**
     * Восстанавливает маршрут от цели к старту по массиву предыдущих станций.
     *
     * @param prev   массив предыдущих станций
     * @param total  общее время маршрута
     * @param target номер конечной станции
     * @return маршрут от старта до цели
     */
    private Route buildRoute(int[] prev, double total, int target) {
        LinkedList<Station> path = new LinkedList<>();
        for (int at = target; at != NO_PREVIOUS; at = prev[at]) {
            path.addFirst(graph.getStation(at));
        }
        return new Route(path, total);
    }

    /**
     * Проверяет, что номер станции допустим.
     *
     * @param id номер станции
     * @throws RouteNotFoundException если номер вне диапазона
     */
    private void checkStation(int id) {
        if (id < 0 || id >= graph.size()) {
            throw new RouteNotFoundException("Неизвестная станция: " + id);
        }
    }
}