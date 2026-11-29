package ru.metro.exception;

/** Ошибка загрузки или проверки данных метро. */
public class MetroDataException extends RuntimeException {

    /**
     * Создаёт исключение с сообщением.
     *
     * @param message описание ошибки
     */
    public MetroDataException(String message) {
        super(message);
    }

    /**
     * Создаёт исключение с сообщением и причиной.
     *
     * @param message описание ошибки
     * @param cause   исходная причина
     */
    public MetroDataException(String message, Throwable cause) {
        super(message, cause);
    }
}