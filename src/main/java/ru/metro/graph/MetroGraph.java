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

    /** Станции графа; порядок совпадает с индексами матрицы. */
    private final List<Station> stations;

    /** Матрица смежности: время перехода между станциями в минутах. */
    private final double[][] matrix;

    /**
     * Создаёт граф и проверяет корректность матрицы.
     * Матрица копируется, чтобы внешний код не мог нарушить инварианты после проверки.
     *
     * @param stations список станций, порядок совпадает с индексами матрицы
     * @param matrix   квадратная симметричная матрица времён
     * @throws MetroDataException если данные не прошли проверку
     */
    public MetroGraph(List<Station> stations, double[][] matrix) {
        if (stations == null || matrix == null) {
            throw new MetroDataException("Список станций и матрица не должны быть null");
        }
        this.stations = List.copyOf(stations);
        this.matrix = copyOf(matrix);
        validate(this.stations, this.matrix);
    }

    /**
     * Создаёт глубокую копию матрицы.
     *
     * @param source исходная матрица
     * @return копия матрицы
     * @throws MetroDataException если какая-либо строка равна null
     */
    private static double[][] copyOf(double[][] source) {
        double[][] copy = new double[source.length][];
        for (int i = 0; i < source.length; i++) {
            if (source[i] == null) {
                throw new MetroDataException("Строка матрицы отсутствует: " + i);
            }
            copy[i] = source[i].clone();
        }
        return copy;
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
     * Возвращает все станции графа.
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
     * Возвращает время перехода между станциями.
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
     * Проверяет размер и содержимое матрицы: сначала форму, затем значения ячеек.
     *
     * @param stations список станций
     * @param matrix   матрица смежности
     * @throws MetroDataException если матрица некорректна
     */
    private static void validate(List<Station> stations, double[][] matrix) {
        int n = stations.size();
        if (n == 0) {
            throw new MetroDataException("Список станций пуст");
        }
        if (matrix.length != n) {
            throw new MetroDataException("Матрица не квадратная: строк " + matrix.length + ", станций " + n);
        }
        for (int row = 0; row < n; row++) {
            checkRowLength(matrix, row, n);
        }
        for (int row = 0; row < n; row++) {
            for (int col = 0; col < n; col++) {
                checkCell(matrix, row, col);
            }
        }
    }

    /**
     * Проверяет длину одной строки матрицы.
     *
     * @param matrix матрица смежности
     * @param row    номер строки
     * @param n      ожидаемая длина строки
     */
    private static void checkRowLength(double[][] matrix, int row, int n) {
        if (matrix[row].length != n) {
            throw new MetroDataException("Неверная длина строки матрицы: " + row);
        }
    }

    /**
     * Проверяет одну ячейку: число, знак, диагональ и симметричность.
     *
     * @param matrix матрица смежности
     * @param row    номер строки
     * @param col    номер столбца
     */
    private static void checkCell(double[][] matrix, int row, int col) {
        double value = matrix[row][col];
        if (Double.isNaN(value)) {
            throw new MetroDataException("Вес ребра равен NaN: " + row + " -> " + col);
        }
        if (value < 0) {
            throw new MetroDataException("Отрицательный вес ребра: " + row + " -> " + col);
        }
        if (row == col && value != 0) {
            throw new MetroDataException("Ненулевое значение на диагонали: " + row);
        }
        if (row != col && value == 0) {
            throw new MetroDataException("Нулевой вес ребра: " + row + " -> " + col);
        }
        if (value != matrix[col][row]) {
            throw new MetroDataException("Матрица несимметрична: " + row + " и " + col);
        }
    }
}