package ru.metro.ui;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import ru.metro.graph.MetroGraph;
import ru.metro.model.Route;
import ru.metro.model.Station;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/** Вертикальная схема маршрута: отправление, пересадки, прибытие и сворачиваемые перегоны. */
public class RouteTimelineView extends VBox {

    /** Толщина цветной линии маршрута. */
    private static final double LINE_WIDTH = 5;

    /** Ширина колонки с маркерами станций. */
    private static final double MARKER_WIDTH = 26;

    /** Цвет фона панели для пустых маркеров пересадок. */
    private static final String PAGE_BACKGROUND = "#1e1f2b";

    /** Граф метро, из которого берётся время перегонов и пересадок. */
    private final MetroGraph graph;

    /**
     * Создаёт панель маршрута.
     *
     * @param graph граф, из которого берётся время перегонов и пересадок
     */
    public RouteTimelineView(MetroGraph graph) {
        this.graph = graph;
        setPadding(new Insets(8, 4, 8, 4));
    }

    /** Очищает панель. */
    public void clear() {
        getChildren().clear();
    }

    /**
     * Показывает маршрут по участкам одной линии.
     *
     * @param route рассчитанный маршрут
     */
    public void show(Route route) {
        getChildren().clear();
        if (route.stations().size() < 2) {
            return;
        }
        List<List<Station>> segments = splitIntoSegments(route.stations());
        boolean startIsTransfer = segments.get(0).size() == 1;
        if (!startIsTransfer) {
            Station first = segments.get(0).get(0);
            getChildren().add(createStopRow(first, "Отправление · " + first.lineName(), first.color()));
        }
        for (int i = 0; i < segments.size(); i++) {
            if (segments.get(i).size() > 1) {
                getChildren().add(createRideRow(segments.get(i)));
            }
            addSegmentEnd(segments, i, startIsTransfer && i == 0);
        }
    }

    /**
     * Делит маршрут на участки, в каждом из которых станции принадлежат одной линии.
     *
     * @param stations станции маршрута
     * @return список участков
     */
    private List<List<Station>> splitIntoSegments(List<Station> stations) {
        List<List<Station>> segments = new ArrayList<>();
        List<Station> current = new ArrayList<>();
        for (Station station : stations) {
            if (!current.isEmpty() && current.get(current.size() - 1).line() != station.line()) {
                segments.add(current);
                current = new ArrayList<>();
            }
            current.add(station);
        }
        segments.add(current);
        return segments;
    }

    /**
     * Добавляет строку в конце участка: пересадку или прибытие.
     *
     * @param segments список участков
     * @param index    номер текущего участка
     * @param isStart  true, если пересадка происходит прямо на станции отправления
     */
    private void addSegmentEnd(List<List<Station>> segments, int index, boolean isStart) {
        List<Station> segment = segments.get(index);
        Station last = segment.get(segment.size() - 1);
        if (index == segments.size() - 1) {
            getChildren().add(createStopRow(last, "Прибытие · " + last.lineName(), null));
        } else {
            Station next = segments.get(index + 1).get(0);
            getChildren().add(createTransferRow(last, next, isStart));
        }
    }

    /**
     * Создаёт строку станции отправления или прибытия.
     *
     * @param station  станция
     * @param subtitle подпись под названием
     * @param lineHex  цвет линии вниз от точки или null, если линии нет
     * @return строка списка
     */
    private HBox createStopRow(Station station, String subtitle, String lineHex) {
        VBox content = createContent(station.name(), subtitle);
        return createRow(lineHex, createDot(station.color(), false), content);
    }

    /**
     * Создаёт строку пересадки между двумя станциями.
     *
     * @param from    станция, с которой переходим
     * @param to      станция, на которую переходим
     * @param isStart true, если пересадка сразу после отправления
     * @return строка списка
     */
    private HBox createTransferRow(Station from, Station to, boolean isStart) {
        double minutes = graph.getWeight(from.id(), to.id());
        String prefix = isStart ? "Отправление · " : "";
        String subtitle = prefix + "Пересадка на «" + to.name() + "» (" + to.lineName() + ") · "
                + formatMinutes(minutes) + " мин";
        return createRow(to.color(), createDot(from.color(), true), createContent(from.name(), subtitle));
    }

    /**
     * Создаёт строку проезда по одной линии с возможностью развернуть станции.
     *
     * @param segment станции участка
     * @return строка списка
     */
    private HBox createRideRow(List<Station> segment) {
        int stops = segment.size() - 1;
        String text = "Ехать " + stops + " " + stationsWord(stops) + " · "
                + formatMinutes(rideMinutes(segment)) + " мин";
        VBox content = new VBox(6);
        content.setPadding(new Insets(2, 0, 14, 0));
        List<Station> middle = segment.subList(1, segment.size() - 1);
        if (middle.isEmpty()) {
            content.getChildren().add(createSubLabel(text));
        } else {
            addExpandable(content, text, middle);
        }
        return createRow(segment.get(0).color(), null, content);
    }

    /**
     * Добавляет раскрывающийся список промежуточных станций.
     *
     * @param content контейнер строки
     * @param text    текст заголовка
     * @param middle  промежуточные станции
     */
    private void addExpandable(VBox content, String text, List<Station> middle) {
        Label toggle = new Label("▸ " + text);
        toggle.getStyleClass().add("ride-toggle");
        VBox details = new VBox(6);
        details.setPadding(new Insets(0, 0, 0, 10));
        middle.forEach(s -> details.getChildren().add(createMiddleStation(s)));
        details.setVisible(false);
        details.setManaged(false);
        toggle.setOnMouseClicked(e -> toggleDetails(toggle, details, text));
        content.getChildren().addAll(toggle, details);
    }

    /**
     * Показывает или скрывает список промежуточных станций.
     *
     * @param toggle  заголовок-переключатель
     * @param details список станций
     * @param text    текст заголовка без стрелки
     */
    private void toggleDetails(Label toggle, VBox details, String text) {
        boolean open = !details.isVisible();
        details.setVisible(open);
        details.setManaged(open);
        toggle.setText((open ? "▾ " : "▸ ") + text);
    }

    /**
     * Создаёт строку промежуточной станции.
     *
     * @param station станция
     * @return строка с цветной точкой и названием
     */
    private HBox createMiddleStation(Station station) {
        HBox row = new HBox(8, new Circle(3.5, Color.web(station.color())), createSubLabel(station.name()));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /**
     * Создаёт блок с названием и подписью.
     *
     * @param title    название станции
     * @param subtitle подпись под названием
     * @return вертикальный блок
     */
    private VBox createContent(String title, String subtitle) {
        Label name = new Label(title);
        name.getStyleClass().add("route-station");
        name.setWrapText(true);
        VBox content = new VBox(2, name, createSubLabel(subtitle));
        content.setPadding(new Insets(0, 0, 14, 0));
        return content;
    }

    /**
     * Создаёт серую подпись.
     *
     * @param text текст
     * @return метка
     */
    private Label createSubLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("route-sub");
        label.setWrapText(true);
        return label;
    }

    /**
     * Создаёт точку на линии маршрута.
     *
     * @param hex    цвет линии
     * @param hollow true для пустой точки (пересадка)
     * @return круг
     */
    private Circle createDot(String hex, boolean hollow) {
        Circle dot = new Circle(7);
        dot.setFill(hollow ? Color.web(PAGE_BACKGROUND) : Color.web(hex));
        dot.setStroke(hollow ? Color.WHITE : Color.web(hex));
        dot.setStrokeWidth(3);
        return dot;
    }

    /**
     * Собирает строку из маркера со линией и содержимого.
     *
     * @param lineHex цвет вертикальной линии или null
     * @param dot     точка или null
     * @param content содержимое строки
     * @return строка списка
     */
    private HBox createRow(String lineHex, Circle dot, Node content) {
        StackPane marker = new StackPane();
        marker.setMinWidth(MARKER_WIDTH);
        marker.setPrefWidth(MARKER_WIDTH);
        marker.setMaxWidth(MARKER_WIDTH);
        if (lineHex != null) {
            marker.getChildren().add(createLine(lineHex));
        }
        if (dot != null) {
            marker.getChildren().add(dot);
            StackPane.setAlignment(dot, Pos.TOP_CENTER);
            StackPane.setMargin(dot, new Insets(2, 0, 0, 0));
        }
        HBox row = new HBox(12, marker, content);
        HBox.setHgrow(content, Priority.ALWAYS);
        return row;
    }

    /**
     * Создаёт вертикальную цветную линию.
     *
     * @param hex цвет в формате #RRGGBB
     * @return область-линия
     */
    private Region createLine(String hex) {
        Region line = new Region();
        line.setMaxWidth(LINE_WIDTH);
        line.setStyle("-fx-background-color: " + hex + ";");
        return line;
    }

    /**
     * Считает время проезда по участку.
     *
     * @param segment станции участка
     * @return время в минутах
     */
    private double rideMinutes(List<Station> segment) {
        return IntStream.range(1, segment.size())
                .mapToDouble(i -> graph.getWeight(segment.get(i - 1).id(), segment.get(i).id()))
                .sum();
    }

    /**
     * Форматирует минуты: целые без дробной части.
     *
     * @param value время в минутах
     * @return строка для показа
     */
    private String formatMinutes(double value) {
        return value == Math.rint(value) ? String.valueOf((int) value) : String.format("%.1f", value);
    }

    /**
     * Подбирает форму слова «станция» для числа.
     *
     * @param count количество станций
     * @return слово в нужной форме
     */
    private String stationsWord(int count) {
        int mod100 = count % 100;
        int mod10 = count % 10;
        if (mod100 >= 11 && mod100 <= 14) {
            return "станций";
        }
        if (mod10 == 1) {
            return "станцию";
        }
        return mod10 >= 2 && mod10 <= 4 ? "станции" : "станций";
    }
}