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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Загружает станции и перегоны из CSV-файлов в resources и строит граф. */
public class MetroDataLoader {

    private static final Logger LOGGER = LogManager.getLogger(MetroDataLoader.class);

    private static final String SEPARATOR = ";";
    private static final int STATION_COLUMNS = 7;
    private static final int EDGE_COLUMNS = 4;
    private static final String TYPE_RIDE = "ride";
    private static final String TYPE_TRANSFER = "transfer";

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

    private List<Station> readStations(String resource) {
        List<Station> stations = readDataLines(resource).stream()
                .map(this::parseStation)
                .collect(Collectors.toList());
        checkSequentialIds(stations);
        checkUniqueNames(stations);
        return stations;
    }

    private Station parseStation(String line) {
        String[] parts = line.split(SEPARATOR, -1);
        if (parts.length < STATION_COLUMNS) {
            throw new MetroDataException("Некорректная строка станции: " + line);
        }
        try {
            return new Station(Integer.parseInt(parts[0].trim()), parts[1].trim(),
                    Integer.parseInt(parts[2].trim()), parts[3].trim(), parts[4].trim(),
                    parseCoordinate(parts[5], line), parseCoordinate(parts[6], line));
        } catch (NumberFormatException e) {
            throw new MetroDataException("Ошибка числа в строке станции: " + line, e);
        }
    }

    private double parseCoordinate(String text, String line) {
        double value;
        try {
            value = Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            throw new MetroDataException("Ошибка координаты в строке станции: " + line, e);
        }
        if (!Double.isFinite(value)) {
            throw new MetroDataException("Координата должна быть конечным числом: " + line);
        }
        return value;
    }

    private void checkSequentialIds(List<Station> stations) {
        for (int i = 0; i < stations.size(); i++) {
            if (stations.get(i).id() != i) {
                throw new MetroDataException("Нарушена нумерация станций на позиции " + i);
            }
        }
    }

    private void checkUniqueNames(List<Station> stations) {
        Map<String, Integer> seen = new HashMap<>();
        for (Station station : stations) {
            String key = normalizeName(station.name());
            if (seen.put(key, station.id()) != null) {
                throw new MetroDataException("Дублирующееся название станции: " + station.name());
            }
        }
    }

    private String normalizeName(String name) {
        return name.trim().toLowerCase(java.util.Locale.ROOT);
    }

    private double[][] createEmptyMatrix(int size) {
        double[][] matrix = new double[size][size];
        for (double[] row : matrix) {
            Arrays.fill(row, MetroGraph.NO_EDGE);
        }
        IntStream.range(0, size).forEach(i -> matrix[i][i] = 0.0);
        return matrix;
    }

    private void fillMatrix(double[][] matrix, List<Station> stations, List<String> edgeLines) {
        Map<String, Station> byName = new HashMap<>();
        for (Station station : stations) {
            byName.put(normalizeName(station.name()), station);
        }
        for (String line : edgeLines) {
            addEdge(matrix, byName, line);
        }
    }

    private void addEdge(double[][] matrix, Map<String, Station> byName, String line) {
        String[] parts = line.split(SEPARATOR, -1);
        if (parts.length < EDGE_COLUMNS) {
            throw new MetroDataException("Некорректная строка перегона: " + line);
        }
        Station from = findStation(byName, parts[0]);
        Station to = findStation(byName, parts[1]);
        double minutes = parseMinutes(parts[2], line);
        String type = parts[3].trim().toLowerCase(java.util.Locale.ROOT);
        checkEdgeType(type, from, to, line);
        matrix[from.id()][to.id()] = minutes;
        matrix[to.id()][from.id()] = minutes;
    }

    private Station findStation(Map<String, Station> byName, String name) {
        Station station = byName.get(normalizeName(name));
        if (station == null) {
            throw new MetroDataException("Неизвестная станция в перегонах: " + name);
        }
        return station;
    }

    private double parseMinutes(String text, String line) {
        double minutes;
        try {
            minutes = Double.parseDouble(text.trim());
        } catch (NumberFormatException e) {
            throw new MetroDataException("Ошибка числа в строке перегона: " + line, e);
        }
        if (!Double.isFinite(minutes) || minutes <= 0) {
            throw new MetroDataException("Время должно быть конечным положительным числом: " + line);
        }
        return minutes;
    }

    private void checkEdgeType(String type, Station from, Station to, String line) {
        if (!TYPE_RIDE.equals(type) && !TYPE_TRANSFER.equals(type)) {
            throw new MetroDataException("Неизвестный тип связи: " + type + " в строке " + line);
        }
        boolean sameLine = from.line() == to.line();
        if (TYPE_RIDE.equals(type) && !sameLine) {
            throw new MetroDataException("Перегон соединяет станции разных линий: " + line);
        }
        if (TYPE_TRANSFER.equals(type) && sameLine) {
            throw new MetroDataException("Пересадка соединяет станции одной линии: " + line);
        }
    }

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