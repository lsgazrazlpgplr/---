package ru.metro;

import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.stage.Stage;
import javafx.util.Duration;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.metro.exception.MetroDataException;
import ru.metro.exception.RouteNotFoundException;
import ru.metro.graph.MetroDataLoader;
import ru.metro.graph.MetroGraph;
import ru.metro.graph.ShortestPathFinder;
import ru.metro.model.Route;
import ru.metro.model.Station;
import ru.metro.ui.MetroMapView;
import ru.metro.ui.RouteTimelineView;

/** Графический интерфейс поиска кратчайшего маршрута в метро Санкт-Петербурга. */
public class MetroApp extends Application {

    /** Журнал событий приложения. */
    private static final Logger LOGGER = LogManager.getLogger(MetroApp.class);

    /** Текст-заполнитель, пока маршрут не рассчитан. */
    private static final String EMPTY_VALUE = "—";

    /** Выпадающий список станции отправления. */
    private final ComboBox<Station> fromBox = new ComboBox<>();

    /** Выпадающий список станции назначения. */
    private final ComboBox<Station> toBox = new ComboBox<>();

    /** Метка со временем в пути. */
    private final Label timeValue = new Label(EMPTY_VALUE);

    /** Метка с числом пересадок. */
    private final Label transfersValue = new Label(EMPTY_VALUE);

    /** Метка с числом перегонов. */
    private final Label stopsValue = new Label(EMPTY_VALUE);

    /** Метка для сообщений пользователю. */
    private final Label messageLabel = new Label();

    /** Карточка с результатами расчёта. */
    private final VBox resultCard = new VBox(12);

    /** Поисковик маршрутов. */
    private ShortestPathFinder finder;

    /** Интерактивная схема метрополитена. */
    private MetroMapView mapView;

    /** Вертикальная лента маршрута. */
    private RouteTimelineView timelineView;

    /**
     * Запускает интерфейс: загружает данные, создаёт компоненты и показывает окно.
     *
     * @param stage главное окно
     */
    @Override
    public void start(Stage stage) {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
                LOGGER.error("Необработанная ошибка в потоке {}", thread.getName(), error));
        MetroGraph graph = loadGraph();
        if (graph == null) {
            Platform.exit();
            return;
        }
        initComponents(graph);
        showStage(stage);
        LOGGER.info("Приложение запущено");
    }

    /**
     * Загружает граф метро из CSV; при ошибке показывает окно с сообщением.
     *
     * @return граф или null, если данные не загрузились
     */
    private MetroGraph loadGraph() {
        try {
            return new MetroDataLoader().load("/stations.csv", "/edges.csv");
        } catch (MetroDataException e) {
            LOGGER.error("Ошибка загрузки данных", e);
            new Alert(Alert.AlertType.ERROR, "Не удалось загрузить данные: " + e.getMessage()).showAndWait();
            return null;
        }
    }

    /**
     * Создаёт поисковик, карту, панель маршрута и настраивает списки станций.
     *
     * @param graph граф метро
     */
    private void initComponents(MetroGraph graph) {
        finder = new ShortestPathFinder(graph);
        mapView = new MetroMapView(graph);
        timelineView = new RouteTimelineView(graph);
        mapView.setOnStationClicked(this::onMapStationClicked);
        mapView.setOnBackgroundClicked(this::resetSelection);
        configureBox(fromBox, "Откуда", graph);
        configureBox(toBox, "Куда", graph);
        fromBox.valueProperty().addListener((o, a, b) -> onSelectionChanged());
        toBox.valueProperty().addListener((o, a, b) -> onSelectionChanged());
    }

    /**
     * Создаёт сцену со стилями и показывает окно.
     *
     * @param stage главное окно
     */
    private void showStage(Stage stage) {
        Scene scene = new Scene(buildRoot(), 1320, 780);
        scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
        scene.setOnKeyPressed(this::onKeyPressed);
        stage.setTitle("Метро Санкт-Петербурга — поиск маршрута");
        stage.setScene(scene);
        stage.show();
    }

    /**
     * Сбрасывает выбор по клавише Esc.
     *
     * @param event событие клавиатуры
     */
    private void onKeyPressed(KeyEvent event) {
        if (event.getCode() == KeyCode.ESCAPE) {
            resetSelection();
        }
    }

    /**
     * Наполняет выпадающий список станциями и настраивает отображение.
     *
     * @param box    выпадающий список
     * @param prompt подсказка для пустого значения
     * @param graph  граф метро
     */
    private void configureBox(ComboBox<Station> box, String prompt, MetroGraph graph) {
        box.setItems(FXCollections.observableArrayList(graph.getStations()));
        box.setMaxWidth(Double.MAX_VALUE);
        box.setVisibleRowCount(12);
        box.setCellFactory(list -> createStationCell(null));
        box.setButtonCell(createStationCell(prompt));
    }

    /**
     * Создаёт ячейку списка с цветной точкой линии.
     *
     * @param emptyText текст для пустого значения или null
     * @return ячейка списка
     */
    private ListCell<Station> createStationCell(String emptyText) {
        return new ListCell<>() {
            @Override
            protected void updateItem(Station station, boolean empty) {
                super.updateItem(station, empty);
                if (empty || station == null) {
                    setText(emptyText);
                    setGraphic(null);
                    return;
                }
                setText(station.name());
                setGraphic(new Circle(6, Color.web(station.color())));
            }
        };
    }

    /**
     * Собирает корневой контейнер: панель управления слева, схема справа.
     *
     * @return корневой элемент сцены
     */
    private HBox buildRoot() {
        HBox.setHgrow(mapView, Priority.ALWAYS);
        HBox root = new HBox(20, buildSidePanel(), mapView);
        root.setPadding(new Insets(20));
        return root;
    }

    /**
     * Собирает левую панель: выбор станций, результат и список маршрута.
     *
     * @return левая панель
     */
    private VBox buildSidePanel() {
        ScrollPane scroll = new ScrollPane(timelineView);
        scroll.setFitToWidth(true);
        scroll.getStyleClass().add("timeline-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        VBox panel = new VBox(12, buildHeader(), buildSelectors(), messageLabel, buildStatsCard(), scroll);
        panel.setPrefWidth(380);
        panel.setMinWidth(380);
        panel.setMaxWidth(380);
        return panel;
    }

    /**
     * Создаёт заголовок и подсказку.
     *
     * @return блок заголовка
     */
    private VBox buildHeader() {
        Label title = new Label("Метро Санкт-Петербурга");
        title.getStyleClass().add("title");
        title.setWrapText(true);
        Label hint = createCaption("Выберите станции в списках или кликните по станциям на карте. "
                + "Клик по пустому месту или Esc — сброс.");
        hint.setWrapText(true);
        return new VBox(6, title, hint);
    }

    /**
     * Создаёт блок выбора станций и кнопки.
     *
     * @return блок выбора
     */
    private VBox buildSelectors() {
        Button swap = new Button("⇅ Поменять местами");
        swap.getStyleClass().add("swap-button");
        swap.setOnAction(e -> swapStations());
        Button reset = new Button("✕ Сбросить");
        reset.getStyleClass().add("swap-button");
        reset.setOnAction(e -> resetSelection());
        Button calculate = new Button("Построить маршрут");
        calculate.getStyleClass().add("primary-button");
        calculate.setMaxWidth(Double.MAX_VALUE);
        calculate.setOnAction(e -> onCalculate());
        messageLabel.getStyleClass().add("error");
        messageLabel.setWrapText(true);
        return new VBox(10, createCaption("Станция отправления"), fromBox, new HBox(8, swap, reset),
                createCaption("Станция назначения"), toBox, calculate);
    }

    /**
     * Создаёт карточку с временем, пересадками и числом перегонов.
     *
     * @return карточка результата
     */
    private VBox buildStatsCard() {
        HBox stats = new HBox(28, createStat("Время в пути", timeValue),
                createStat("Пересадок", transfersValue), createStat("Перегонов", stopsValue));
        stats.setAlignment(Pos.CENTER_LEFT);
        resultCard.getChildren().setAll(stats);
        resultCard.getStyleClass().add("card");
        return resultCard;
    }

    /**
     * Создаёт серую подпись.
     *
     * @param text текст подписи
     * @return метка
     */
    private Label createCaption(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("caption");
        return label;
    }

    /**
     * Создаёт блок «подпись и крупное значение».
     *
     * @param caption подпись
     * @param value   метка со значением
     * @return вертикальный блок
     */
    private VBox createStat(String caption, Label value) {
        value.getStyleClass().add("value");
        return new VBox(2, createCaption(caption), value);
    }

    /** Меняет станции отправления и назначения местами. */
    private void swapStations() {
        Station tmp = fromBox.getValue();
        fromBox.setValue(toBox.getValue());
        toBox.setValue(tmp);
    }

    /** Сбрасывает выбор станций и маршрут и возвращает камеру на всю схему. */
    private void resetSelection() {
        fromBox.setValue(null);
        toBox.setValue(null);
        clearResult();
        mapView.setSelection(null, null);
        mapView.resetView();
    }

    /** Реагирует на изменение выбранных станций: очищает результат и обновляет метки на схеме. */
    private void onSelectionChanged() {
        clearResult();
        mapView.setSelection(fromBox.getValue(), toBox.getValue());
    }

    /** Очищает схему, список маршрута, значения и сообщение об ошибке. */
    private void clearResult() {
        mapView.clearRoute();
        timelineView.clear();
        timeValue.setText(EMPTY_VALUE);
        transfersValue.setText(EMPTY_VALUE);
        stopsValue.setText(EMPTY_VALUE);
        messageLabel.setText("");
    }

    /**
     * Обрабатывает клик по станции на схеме: первый клик — старт, второй — конец и расчёт.
     *
     * @param station выбранная станция
     */
    private void onMapStationClicked(Station station) {
        if (fromBox.getValue() == null || toBox.getValue() != null) {
            toBox.setValue(null);
            fromBox.setValue(station);
        } else if (!station.equals(fromBox.getValue())) {
            toBox.setValue(station);
            calculateRoute(fromBox.getValue(), station);
        }
    }

    /** Проверяет выбор станций и запускает расчёт маршрута по кнопке. */
    private void onCalculate() {
        Station from = fromBox.getValue();
        Station to = toBox.getValue();
        if (from == null || to == null) {
            showError("Выберите обе станции");
        } else if (from.equals(to)) {
            showError("Выберите разные станции");
        } else {
            calculateRoute(from, to);
        }
    }

    /**
     * Считает маршрут и показывает результат или сообщение об ошибке.
     *
     * @param from станция отправления
     * @param to   станция назначения
     */
    private void calculateRoute(Station from, Station to) {
        try {
            showRoute(finder.findPath(from.id(), to.id()));
        } catch (RouteNotFoundException e) {
            showError(e.getMessage());
        }
    }

    /**
     * Показывает результат расчёта в карточке, списке и на схеме.
     *
     * @param route рассчитанный маршрут
     */
    private void showRoute(Route route) {
        messageLabel.setText("");
        timeValue.setText(String.format("%.1f мин", route.totalMinutes()));
        transfersValue.setText(String.valueOf(route.transfers()));
        stopsValue.setText(String.valueOf(route.stations().size() - 1));
        timelineView.show(route);
        mapView.showRoute(route);
        FadeTransition fade = new FadeTransition(Duration.millis(450), resultCard);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    /**
     * Показывает сообщение пользователю и пишет его в лог.
     *
     * @param text текст сообщения
     */
    private void showError(String text) {
        LOGGER.warn("Сообщение пользователю: {}", text);
        messageLabel.setText(text);
    }
}