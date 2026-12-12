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

    public int size() {
        return stations.size();
    }

    public List<Station> getStations() {
        return Collections.unmodifiableList(stations);
    }

    public Station getStation(int id) {
        return stations.get(id);
    }

    public double getWeight(int from, int to) {
        return matrix[from][to];
    }

    public boolean hasEdge(int from, int to) {
        return from != to && matrix[from][to] != NO_EDGE;
    }

    public Optional<Station> findByName(String name) {
        return stations.stream()
                .filter(s -> s.name().equalsIgnoreCase(name.trim()))
                .findFirst();
    }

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

    private static void validateRow(double[][] matrix, int row, int n) {
        if (matrix[row].length != n) {
            throw new MetroDataException("Неверная длина строки матрицы: " + row);
        }
        for (int col = 0; col < n; col++) {
            checkCell(matrix, row, col);
        }
    }

    private static void checkCell(double[][] matrix, int row, int col) {
        double value = matrix[row][col];
        if (Double.isNaN(value)) {
            throw new MetroDataException("Вес ребра равен NaN: " + row + " -> " + col);
        }
        if (value < 0) {
            throw new MetroDataException("Отрицательный вес ребра: " + row + " -> " + col);
        }
        if (Double.compare(value, matrix[col][row]) != 0) {
            throw new MetroDataException("Матрица несимметрична: " + row + " и " + col);
        }
    }
}