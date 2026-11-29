package ru.metro;

import javafx.application.Application;

/** Точка входа для запуска из JAR: JavaFX нельзя стартовать напрямую из класса-наследника Application. */
public class Launcher {

    /**
     * Запускает приложение.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        Application.launch(MetroApp.class, args);
    }
}