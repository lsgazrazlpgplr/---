package ru.metro.graph;

import ru.metro.exception.MetroDataException;
import ru.metro.model.Station;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

/** Граф метро: станции и матрица смежности (вес ребра — время в минутах). */
public class MetroGraph {

    /** Значение в матрице для отсутствующего ребра. */
    public static final double NO_EDGE = Double.POSITIVE_INFINITY;

    private final List<Station> stations;
    private final double[][] matrix;

    /**
     * Создаёт граф и проверяет корректность матрицы.
     *
     * @param stations список станций, порядок совпадает с индексами матрицы
     * @param matrix   квадратная симметричная матрица времён
     * @throws MetroDataException если данные не прошли проверку
     */
    public MetroGraph(List<Station> stations, double[][] matrix) {
        validate(stations, matrix);
        this.stations = List.copyOf(stations);
        this.matrix = matrix;
    }

    /**
     * Возвращает число станций.
     *
     * @return размер графа
     */
    public int size() {
        return stations.size();
    }

    /**
     * Возвращает все станции.
     *
     * @return неизменяемый список станций
     */
    public List<Station> getStations() {
        return Collections.unmodifiableList(stations);
    }

    /**
     * Возвращает станцию по номеру.
     *
     * @param id номер вершины
     * @return станция
     */
    public Station getStation(int id) {
        return stations.get(id);
    }

    /**
     * Возвращает вес ребра между станциями.
     *
     * @param from номер начальной вершины
     * @param to   номер конечной вершины
     * @return время в минутах или {@link #NO_EDGE}
     */
    public double getWeight(int from, int to) {
        return matrix[from][to];
    }

    /**
     * Проверяет наличие прямого перехода между станциями.
     *
     * @param from номер начальной вершины
     * @param to   номер конечной вершины
     * @return true, если ребро существует
     */
    public boolean hasEdge(int from, int to) {
        return from != to && matrix[from][to] != NO_EDGE;
    }

    /**
     * Ищет станцию по названию без учёта регистра.
     *
     * @param name название станции
     * @return найденная станция или пустой результат
     */
    public Optional<Station> findByName(String name) {
        return stations.stream()
                .filter(s -> s.name().equalsIgnoreCase(name.trim()))
                .findFirst();
    }

    /**
     * Проверяет размер и содержимое матрицы.
     *
     * @param stations список станций
     * @param matrix   матрица смежности
     */
    private static void validate(List<Station> stations, double[][] matrix) {
        int n = stations.size();
        if (n == 0) {
            throw new MetroDataException("Список станций пуст");
        }
        if (matrix.length != n) {
            throw new MetroDataException("Матрица не квадратная: строк " + matrix.length + ", станций " + n);
        }
        for (int i = 0; i < n; i++) {
            validateRow(matrix, i, n);
        }
    }

    /**
     * Проверяет одну строку матрицы.
     *
     * @param matrix матрица смежности
     * @param row    номер строки
     * @param n      ожидаемый размер
     */
    private static void validateRow(double[][] matrix, int row, int n) {
        if (matrix[row].length != n) {
            throw new MetroDataException("Неверная длина строки матрицы: " + row);
        }
        for (int col = 0; col < n; col++) {
            checkCell(matrix, row, col);
        }
    }

    /**
     * Проверяет одну ячейку: вес неотрицателен и матрица симметрична.
     *
     * @param matrix матрица смежности
     * @param row    номер строки
     * @param col    номер столбца
     */
    private static void checkCell(double[][] matrix, int row, int col) {
        if (matrix[row][col] < 0) {
            throw new MetroDataException("Отрицательный вес ребра: " + row + " -> " + col);
        }
        if (matrix[row][col] != matrix[col][row]) {
            throw new MetroDataException("Матрица несимметрична: " + row + " и " + col);
        }
    }
}