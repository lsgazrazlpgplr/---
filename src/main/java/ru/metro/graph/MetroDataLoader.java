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
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Загружает станции и перегоны из CSV-файлов в resources и строит граф. */
public class MetroDataLoader {

    /** Журнал событий загрузчика. */
    private static final Logger LOGGER = LogManager.getLogger(MetroDataLoader.class);

    /** Разделитель полей в CSV-файлах. */
    private static final String SEPARATOR = ";";

    /** Ожидаемое число столбцов в строке станции. */
    private static final int STATION_COLUMNS = 7;

    /** Ожидаемое число столбцов в строке перегона. */
    private static final int EDGE_COLUMNS = 4;

    /** Тип связи «перегон». */
    private static final String TYPE_RIDE = "ride";

    /** Тип связи «пересадка». */
    private static final String TYPE_TRANSFER = "transfer";

    /** Допустимый формат цвета линии: #RRGGBB. */
    private static final Pattern COLOR_PATTERN = Pattern.compile("^#[0-9A-Fa-f]{6}$");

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
     * Читает и проверяет список станций из файла.
     *
     * @param resource путь к файлу станций
     * @return станции в порядке файла
     */
    private List<Station> readStations(String resource) {
        List<Station> stations = readDataLines(resource).stream()
                .map(this::parseStation)
                .collect(Collectors.toList());
        checkSequentialIds(stations);
        checkUniqueNames(stations);
        return stations;
    }

    /**
     * Разбирает одну строку файла станций.
     *
     * @param line строка вида id;name;line;lineName;color;x;y
     * @return станция
     */
    private Station parseStation(String line) {
        String[] parts = line.split(SEPARATOR, -1);
        if (parts.length < STATION_COLUMNS) {
            throw new MetroDataException("Некорректная строка станции: " + line);
        }
        String name = parts[1].trim();
        String color = parts[4].trim();
        if (name.isEmpty()) {
            throw new MetroDataException("Пустое название станции: " + line);
        }
        if (!COLOR_PATTERN.matcher(color).matches()) {
            throw new MetroDataException("Цвет должен быть в формате #RRGGBB: " + line);
        }
        try {
            return new Station(Integer.parseInt(parts[0].trim()), name,
                    Integer.parseInt(parts[2].trim()), parts[3].trim(), color,
                    parseCoordinate(parts[5], line), parseCoordinate(parts[6], line));
        } catch (NumberFormatException e) {
            throw new MetroDataException("Ошибка числа в строке станции: " + line, e);
        }
    }

    /**
     * Разбирает координату станции.
     *
     * @param text текст с числом
     * @param line исходная строка для сообщения об ошибке
     * @return значение координаты
     */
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

    /**
     * Проверяет, что идентификаторы станций идут подряд с нуля.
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
     * Проверяет, что названия станций не повторяются.
     *
     * @param stations список станций
     */
    private void checkUniqueNames(List<Station> stations) {
        Map<String, Integer> seen = new HashMap<>();
        for (Station station : stations) {
            String key = normalizeName(station.name());
            if (seen.put(key, station.id()) != null) {
                throw new MetroDataException("Дублирующееся название станции: " + station.name());
            }
        }
    }

    /**
     * Приводит название станции к виду для сравнения.
     *
     * @param name исходное название
     * @return название без пробелов по краям в нижнем регистре
     */
    private String normalizeName(String name) {
        return name.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * Создаёт матрицу без рёбер с нулевой диагональю.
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
     * Заполняет матрицу рёбрами из строк файла перегонов.
     *
     * @param matrix    матрица смежности
     * @param stations  список станций
     * @param edgeLines строки файла перегонов
     */
    private void fillMatrix(double[][] matrix, List<Station> stations, List<String> edgeLines) {
        Map<String, Station> byName = new HashMap<>();
        for (Station station : stations) {
            byName.put(normalizeName(station.name()), station);
        }
        for (String line : edgeLines) {
            addEdge(matrix, byName, line);
        }
    }

    /**
     * Добавляет в матрицу одно двустороннее ребро по строке файла.
     *
     * @param matrix матрица смежности
     * @param byName станции по нормализованным названиям
     * @param line   строка вида from;to;minutes;type
     */
    private void addEdge(double[][] matrix, Map<String, Station> byName, String line) {
        String[] parts = line.split(SEPARATOR, -1);
        if (parts.length < EDGE_COLUMNS) {
            throw new MetroDataException("Некорректная строка перегона: " + line);
        }
        Station from = findStation(byName, parts[0]);
        Station to = findStation(byName, parts[1]);
        if (from.id() == to.id()) {
            throw new MetroDataException("Связь соединяет станцию саму с собой: " + line);
        }
        double minutes = parseMinutes(parts[2], line);
        String type = parts[3].trim().toLowerCase(Locale.ROOT);
        checkEdgeType(type, from, to, line);
        matrix[from.id()][to.id()] = minutes;
        matrix[to.id()][from.id()] = minutes;
    }

    /**
     * Находит станцию по названию.
     *
     * @param byName станции по нормализованным названиям
     * @param name   название станции из файла
     * @return найденная станция
     */
    private Station findStation(Map<String, Station> byName, String name) {
        Station station = byName.get(normalizeName(name));
        if (station == null) {
            throw new MetroDataException("Неизвестная станция в перегонах: " + name);
        }
        return station;
    }

    /**
     * Разбирает время перегона и проверяет, что оно конечное и положительное.
     *
     * @param text текст с числом
     * @param line исходная строка для сообщения об ошибке
     * @return время в минутах
     */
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

    /**
     * Проверяет, что тип связи допустим и соответствует линиям станций.
     *
     * @param type тип связи из файла
     * @param from станция отправления
     * @param to   станция назначения
     * @param line исходная строка для сообщения об ошибке
     */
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