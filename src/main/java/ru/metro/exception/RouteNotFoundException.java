package ru.metro.exception;

/** Маршрут между станциями не найден или запрос некорректен. */
public class RouteNotFoundException extends RuntimeException {

    /**
     * Создаёт исключение с сообщением.
     *
     * @param message описание ошибки
     */
    public RouteNotFoundException(String message) {
        super(message);
    }
}