package ru.metro.model;

/**
 * Станция метро.
 *
 * @param id       номер вершины в матрице смежности
 * @param name     название
 * @param line     номер линии
 * @param lineName название линии
 * @param color    цвет линии в формате #RRGGBB
 * @param x        координата x на схеме
 * @param y        координата y на схеме
 */
public record Station(int id, String name, int line, String lineName, String color, double x, double y) {
}