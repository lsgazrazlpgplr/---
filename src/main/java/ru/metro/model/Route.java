package ru.metro.model;

import java.util.List;
import java.util.stream.IntStream;

/**
 * Результат расчёта маршрута.
 *
 * @param stations     станции маршрута по порядку
 * @param totalMinutes общее время в минутах
 */
public record Route(List<Station> stations, double totalMinutes) {

    /**
     * Создаёт маршрут и делает список станций неизменяемым.
     *
     * @param stations     станции маршрута по порядку
     * @param totalMinutes общее время в минутах
     */

    public Route {
        stations = List.copyOf(stations);
    }

    /**
     * Считает количество смен линии на маршруте.
     *
     * @return число пересадок
     */
    public int transfers() {
        return (int) IntStream.range(1, stations.size())
                .filter(i -> stations.get(i).line() != stations.get(i - 1).line())
                .count();
    }
}