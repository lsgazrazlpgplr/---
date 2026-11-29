package ru.metro.graph;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.metro.exception.MetroDataException;
import ru.metro.model.Station;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Загружает станции и перегоны из CSV-файлов в resources и строит граф. */
public class MetroDataLoader {

    private static final Logger LOGGER = LogManager.getLogger(MetroDataLoader.class);
    private static final String SEPARATOR = ";";
    private static final int STATION_COLUMNS = 7;
    private static final int EDGE_COLUMNS = 3;

    /**
     * Загружает граф метро из двух CSV-файлов.
     *
     * @param stationsResource путь к файлу станций в resources
     * @param edgesResource    путь к файлу перегонов и пересадок в resources
     * @return готовый граф с матрицей смежности
     * @throws MetroDataException если данные не найдены или некорректны
     */
    public MetroGraph load(String stationsResource, String edgesResource) {
        List<Station> stations = readStations(stationsResource);
        double[][] matrix = createEmptyMatrix(stations.size());
        fillMatrix(matrix, stations, readDataLines(edgesResource));
        LOGGER.info("Загружено станций: {}", stations.size());
        return new MetroGraph(stations, matrix);
    }

    /**
     * Читает список станций из файла.
     *
     * @param resource путь к файлу в resources
     * @return станции в порядке файла
     */
    private List<Station> readStations(String resource) {
        List<Station> stations = readDataLines(resource).stream()
                .map(this::parseStation)
                .collect(Collectors.toList());
        checkSequentialIds(stations);
        return stations;
    }

    /**
     * Разбирает одну строку файла станций.
     *
     * @param line строка вида id;name;line;lineName;color;x;y
     * @return станция
     */
    private Station parseStation(String line) {
        String[] parts = line.split(SEPARATOR);
        if (parts.length < STATION_COLUMNS) {
            throw new MetroDataException("Некорректная строка станции: " + line);
        }
        try {
            return new Station(Integer.parseInt(parts[0].trim()), parts[1].trim(),
                    Integer.parseInt(parts[2].trim()), parts[3].trim(), parts[4].trim(),
                    Double.parseDouble(parts[5].trim()), Double.parseDouble(parts[6].trim()));
        } catch (NumberFormatException e) {
            throw new MetroDataException("Ошибка числа в строке станции: " + line, e);
        }
    }

    /**
     * Проверяет, что номера станций идут подряд с нуля.
     *
     * @param stations список станций
     */
    private void checkSequentialIds(List<Station> stations) {
        for (int i = 0; i < stations.size(); i++) {
            if (stations.get(i).id() != i) {
                throw new MetroDataException("Нарушена нумерация станций на позиции " + i);
            }
        }
    }

    /**
     * Создаёт матрицу без рёбер: нули на диагонали, остальное — отсутствие перехода.
     *
     * @param size количество станций
     * @return заготовка матрицы смежности
     */
    private double[][] createEmptyMatrix(int size) {
        double[][] matrix = new double[size][size];
        for (double[] row : matrix) {
            Arrays.fill(row, MetroGraph.NO_EDGE);
        }
        IntStream.range(0, size).forEach(i -> matrix[i][i] = 0.0);
        return matrix;
    }

    /**
     * Заполняет матрицу рёбрами из файла перегонов.
     *
     * @param matrix    матрица смежности
     * @param stations  список станций
     * @param edgeLines строки файла перегонов
     */
    private void fillMatrix(double[][] matrix, List<Station> stations, List<String> edgeLines) {
        Map<String, Integer> idByName = stations.stream()
                .collect(Collectors.toMap(Station::name, Station::id));
        for (String line : edgeLines) {
            addEdge(matrix, idByName, line);
        }
    }

    /**
     * Добавляет одно двустороннее ребро в матрицу.
     *
     * @param matrix   матрица смежности
     * @param idByName номера станций по названиям
     * @param line     строка вида from;to;minutes;type
     */
    private void addEdge(double[][] matrix, Map<String, Integer> idByName, String line) {
        String[] parts = line.split(SEPARATOR);
        if (parts.length < EDGE_COLUMNS) {
            throw new MetroDataException("Некорректная строка перегона: " + line);
        }
        int from = findId(idByName, parts[0]);
        int to = findId(idByName, parts[1]);
        double minutes = parseMinutes(parts[2], line);
        matrix[from][to] = minutes;
        matrix[to][from] = minutes;
    }

    /**
     * Находит номер станции по названию.
     *
     * @param idByName номера станций по названиям
     * @param name     название станции
     * @return номер вершины
     */
    private int findId(Map<String, Integer> idByName, String name) {
        Integer id = idByName.get(name.trim());
        if (id == null) {
            throw new MetroDataException("Неизвестная станция в перегонах: " + name);
        }
        return id;
    }

    /**
     * Разбирает время перегона и проверяет, что оно положительное.
     *
     * @param text текст с числом
     * @param line исходная строка для сообщения об ошибке
     * @return время в минутах
     */
    private double parseMinutes(String text, String line) {
        try {
            double minutes = Double.parseDouble(text.trim());
            if (minutes <= 0) {
                throw new MetroDataException("Время должно быть положительным: " + line);
            }
            return minutes;
        } catch (NumberFormatException e) {
            throw new MetroDataException("Ошибка числа в строке перегона: " + line, e);
        }
    }

    /**
     * Читает строки файла из resources, пропуская заголовок и пустые строки.
     *
     * @param resource путь к файлу в resources
     * @return строки с данными
     */
    private List<String> readDataLines(String resource) {
        try (InputStream in = MetroDataLoader.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new MetroDataException("Файл не найден: " + resource);
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            return reader.lines()
                    .map(l -> l.replace("\uFEFF", "").trim())
                    .filter(l -> !l.isEmpty())
                    .skip(1)
                    .collect(Collectors.toList());
        } catch (IOException | UncheckedIOException e) {
            LOGGER.error("Ошибка чтения файла {}", resource, e);
            throw new MetroDataException("Не удалось прочитать файл: " + resource, e);
        }
    }
}