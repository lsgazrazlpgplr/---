package ru.metro.ui;

import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.Timeline;
import javafx.beans.property.DoubleProperty;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.scene.Cursor;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;
import ru.metro.graph.MetroGraph;
import ru.metro.model.Route;
import ru.metro.model.Station;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.DoubleSummaryStatistics;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/** Интерактивная схема метро: перемещение, масштабирование, выбор станций, подсветка маршрута. */
public class MetroMapView extends Pane {

    /** Цвет фона схемы. */
    private static final Color BACKGROUND = Color.web("#232536");

    /** Цвет подписей станций. */
    private static final Color LABEL_COLOR = Color.web("#e8e9f3");

    /** Минимальный масштаб схемы. */
    private static final double MIN_SCALE = 0.35;

    /** Максимальный масштаб схемы. */
    private static final double MAX_SCALE = 4.0;

    /** Максимальный масштаб при автоматической подгонке. */
    private static final double MAX_FIT_SCALE = 2.0;

    /** Масштаб, начиная с которого показываются подписи всех станций. */
    private static final double LABEL_SCALE = 1.1;

    /** Радиус в пикселях для выбора станции мышью. */
    private static final double HIT_RADIUS = 14;

    /** Смещение в пикселях, после которого действие считается перетаскиванием. */
    private static final double DRAG_THRESHOLD = 4;

    /** Отступ при автоматической подгонке схемы под окно. */
    private static final double FIT_PADDING = 70;

    /** Граф метро, отображаемый на схеме. */
    private final MetroGraph graph;

    /** Пары станций, соединённых рёбрами. */
    private final List<Station[]> connections;

    /** Холст для отрисовки схемы. */
    private final Canvas canvas = new Canvas();

    /** Текущий масштаб схемы. */
    private final DoubleProperty scale = new SimpleDoubleProperty(0.6);

    /** Смещение схемы по оси X. */
    private final DoubleProperty offsetX = new SimpleDoubleProperty();

    /** Смещение схемы по оси Y. */
    private final DoubleProperty offsetY = new SimpleDoubleProperty();

    /** Прогресс анимации маршрута от 0 до 1. */
    private final DoubleProperty progress = new SimpleDoubleProperty(1);

    /** Станции текущего маршрута. */
    private List<Station> route = List.of();

    /** Станция отправления. */
    private Station start;

    /** Станция назначения. */
    private Station end;

    /** Станция под курсором. */
    private Station hovered;

    /** Обработчик клика по станции. */
    private Consumer<Station> onStationClicked = station -> { };

    /** Обработчик клика по пустому месту схемы. */
    private Runnable onBackgroundClicked = () -> { };

    /** Анимация перемещения камеры. */
    private Timeline viewAnimation;

    /** Анимация построения маршрута. */
    private Timeline routeAnimation;

    /** Координата X нажатия кнопки мыши. */
    private double pressX;

    /** Координата Y нажатия кнопки мыши. */
    private double pressY;

    /** Предыдущая координата X при перетаскивании. */
    private double lastX;

    /** Предыдущая координата Y при перетаскивании. */
    private double lastY;

    /** Признак того, что схема перетаскивается, а не нажата. */
    private boolean dragged;

    /** Признак того, что схема уже подогнана под размер окна. */
    private boolean fitted;

    /**
     * Создаёт схему для заданного графа метро.
     *
     * @param graph граф метро с координатами станций
     */
    public MetroMapView(MetroGraph graph) {
        this.graph = graph;
        this.connections = buildConnections(graph);
        getChildren().add(canvas);
        setMinSize(0, 0);
        setPrefSize(700, 700);
        setMaxSize(Double.MAX_VALUE, Double.MAX_VALUE);
        canvas.widthProperty().bind(widthProperty());
        canvas.heightProperty().bind(heightProperty());
        installClip();
        installRedrawListeners();
        installMouseHandlers();
    }

    /**
     * Задаёт действие при клике по станции.
     *
     * @param handler обработчик, получающий выбранную станцию
     */
    public void setOnStationClicked(Consumer<Station> handler) {
        this.onStationClicked = handler;
    }

    /**
     * Задаёт действие при клике по пустому месту карты.
     *
     * @param handler обработчик клика
     */
    public void setOnBackgroundClicked(Runnable handler) {
        this.onBackgroundClicked = handler;
    }

    /**
     * Отмечает выбранные станции отправления и назначения; маршрут при этом сбрасывается.
     *
     * @param from станция отправления или null
     * @param to   станция назначения или null
     */
    public void setSelection(Station from, Station to) {
        this.start = from;
        this.end = to;
        clearRoute();
    }

    /** Убирает подсветку маршрута. */
    public void clearRoute() {
        stopAnimation(routeAnimation);
        route = List.of();
        progress.set(1);
        draw();
    }

    /** Плавно возвращает камеру к виду на всю схему. */
    public void resetView() {
        fitTo(graph.getStations(), true);
    }

    /**
     * Показывает маршрут с анимацией и подгоняет масштаб под него.
     *
     * @param result рассчитанный маршрут
     */
    public void showRoute(Route result) {
        stopAnimation(routeAnimation);
        route = result.stations();
        start = route.get(0);
        end = route.get(route.size() - 1);
        progress.set(0);
        fitTo(route, true);
        routeAnimation = new Timeline(new KeyFrame(Duration.millis(1000),
                new KeyValue(progress, 1, Interpolator.EASE_BOTH)));
        routeAnimation.play();
    }

    /**
     * Собирает список всех рёбер графа для быстрой отрисовки.
     *
     * @param graph граф метро
     * @return пары соединённых станций
     */
    private static List<Station[]> buildConnections(MetroGraph graph) {
        List<Station[]> result = new ArrayList<>();
        List<Station> all = graph.getStations();
        for (int i = 0; i < all.size(); i++) {
            for (int j = i + 1; j < all.size(); j++) {
                if (graph.hasEdge(i, j)) {
                    result.add(new Station[]{all.get(i), all.get(j)});
                }
            }
        }
        return result;
    }

    /** Скругляет углы области схемы. */
    private void installClip() {
        Rectangle clip = new Rectangle();
        clip.setArcWidth(28);
        clip.setArcHeight(28);
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);
    }

    /** Подключает перерисовку при изменении масштаба, смещения, прогресса и размера. */
    private void installRedrawListeners() {
        for (DoubleProperty property : List.of(scale, offsetX, offsetY, progress)) {
            property.addListener((o, a, b) -> draw());
        }
        widthProperty().addListener((o, a, b) -> onResized());
        heightProperty().addListener((o, a, b) -> onResized());
    }

    /** Подключает обработчики мыши. */
    private void installMouseHandlers() {
        setOnScroll(this::onScroll);
        setOnMousePressed(this::onPress);
        setOnMouseDragged(this::onDrag);
        setOnMouseReleased(this::onRelease);
        setOnMouseMoved(this::onHover);
    }

    /** При первом появлении подгоняет вид под всю схему и перерисовывает её. */
    private void onResized() {
        if (!fitted && getWidth() > 0 && getHeight() > 0) {
            fitted = true;
            fitTo(graph.getStations(), false);
        }
        draw();
    }

    /**
     * Масштабирует схему колесом мыши вокруг курсора.
     *
     * @param e событие прокрутки
     */
    private void onScroll(ScrollEvent e) {
        double newScale = clamp(scale.get() * Math.exp(e.getDeltaY() * 0.0015), MIN_SCALE, MAX_SCALE);
        double ratio = newScale / scale.get();
        offsetX.set(e.getX() - (e.getX() - offsetX.get()) * ratio);
        offsetY.set(e.getY() - (e.getY() - offsetY.get()) * ratio);
        scale.set(newScale);
    }

    /**
     * Запоминает точку нажатия кнопки мыши.
     *
     * @param e событие мыши
     */
    private void onPress(MouseEvent e) {
        pressX = e.getX();
        pressY = e.getY();
        lastX = pressX;
        lastY = pressY;
        dragged = false;
    }

    /**
     * Перемещает схему при перетаскивании.
     *
     * @param e событие мыши
     */
    private void onDrag(MouseEvent e) {
        if (Math.hypot(e.getX() - pressX, e.getY() - pressY) > DRAG_THRESHOLD) {
            dragged = true;
        }
        if (dragged) {
            setCursor(Cursor.CLOSED_HAND);
            offsetX.set(offsetX.get() + e.getX() - lastX);
            offsetY.set(offsetY.get() + e.getY() - lastY);
        }
        lastX = e.getX();
        lastY = e.getY();
    }

    /**
     * Обрабатывает отпускание кнопки: клик по станции или по пустому месту.
     *
     * @param e событие мыши
     */
    private void onRelease(MouseEvent e) {
        setCursor(Cursor.DEFAULT);
        if (!dragged) {
            findStationAt(e.getX(), e.getY()).ifPresentOrElse(onStationClicked, onBackgroundClicked);
        }
    }

    /**
     * Подсвечивает станцию под курсором.
     *
     * @param e событие мыши
     */
    private void onHover(MouseEvent e) {
        Station found = findStationAt(e.getX(), e.getY()).orElse(null);
        if (!Objects.equals(found, hovered)) {
            hovered = found;
            setCursor(found != null ? Cursor.HAND : Cursor.DEFAULT);
            draw();
        }
    }

    /**
     * Ищет ближайшую станцию к точке экрана.
     *
     * @param x координата x на экране
     * @param y координата y на экране
     * @return станция в радиусе клика или пустой результат
     */
    private Optional<Station> findStationAt(double x, double y) {
        return graph.getStations().stream()
                .filter(s -> distanceTo(s, x, y) <= HIT_RADIUS)
                .min(Comparator.comparingDouble(s -> distanceTo(s, x, y)));
    }

    /**
     * Считает расстояние от станции до точки на экране.
     *
     * @param s станция
     * @param x координата x на экране
     * @param y координата y на экране
     * @return расстояние в пикселях
     */
    private double distanceTo(Station s, double x, double y) {
        return Math.hypot(screenX(s) - x, screenY(s) - y);
    }

    /**
     * Переводит координату станции в координату экрана по x.
     *
     * @param s станция
     * @return x на экране
     */
    private double screenX(Station s) {
        return s.x() * scale.get() + offsetX.get();
    }

    /**
     * Переводит координату станции в координату экрана по y.
     *
     * @param s станция
     * @return y на экране
     */
    private double screenY(Station s) {
        return s.y() * scale.get() + offsetY.get();
    }

    /**
     * Подбирает масштаб и смещение так, чтобы заданные станции поместились на экране.
     *
     * @param stations станции, которые должны быть видны
     * @param animate  true для плавного перехода
     */
    private void fitTo(List<Station> stations, boolean animate) {
        if (getWidth() <= 0 || getHeight() <= 0 || stations.isEmpty()) {
            return;
        }
        DoubleSummaryStatistics xs = stations.stream().mapToDouble(Station::x).summaryStatistics();
        DoubleSummaryStatistics ys = stations.stream().mapToDouble(Station::y).summaryStatistics();
        double width = Math.max(xs.getMax() - xs.getMin(), 1);
        double height = Math.max(ys.getMax() - ys.getMin(), 1);
        double newScale = clamp(Math.min((getWidth() - 2 * FIT_PADDING) / width,
                (getHeight() - 2 * FIT_PADDING) / height), MIN_SCALE, MAX_FIT_SCALE);
        double newX = getWidth() / 2 - (xs.getMin() + xs.getMax()) / 2 * newScale;
        double newY = getHeight() / 2 - (ys.getMin() + ys.getMax()) / 2 * newScale;
        applyView(newScale, newX, newY, animate);
    }

    /**
     * Применяет масштаб и смещение сразу или плавно.
     *
     * @param newScale новый масштаб
     * @param newX     новое смещение по x
     * @param newY     новое смещение по y
     * @param animate  true для плавного перехода
     */
    private void applyView(double newScale, double newX, double newY, boolean animate) {
        stopAnimation(viewAnimation);
        if (!animate) {
            scale.set(newScale);
            offsetX.set(newX);
            offsetY.set(newY);
            return;
        }
        viewAnimation = new Timeline(new KeyFrame(Duration.millis(650),
                new KeyValue(scale, newScale, Interpolator.EASE_BOTH),
                new KeyValue(offsetX, newX, Interpolator.EASE_BOTH),
                new KeyValue(offsetY, newY, Interpolator.EASE_BOTH)));
        viewAnimation.play();
    }

    /**
     * Останавливает анимацию, если она запущена.
     *
     * @param animation анимация или null
     */
    private static void stopAnimation(Timeline animation) {
        if (animation != null) {
            animation.stop();
        }
    }

    /**
     * Ограничивает значение диапазоном.
     *
     * @param value исходное значение
     * @param min   нижняя граница
     * @param max   верхняя граница
     * @return значение в пределах [min, max]
     */
    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Полностью перерисовывает схему. */
    private void draw() {
        GraphicsContext g = canvas.getGraphicsContext2D();
        g.setFill(BACKGROUND);
        g.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
        g.setLineCap(StrokeLineCap.ROUND);
        drawConnections(g);
        drawRoute(g);
        drawStations(g);
        drawLabels(g);
    }

    /**
     * Рисует линии метро и пересадки.
     *
     * @param g контекст рисования
     */
    private void drawConnections(GraphicsContext g) {
        boolean dim = !route.isEmpty();
        for (Station[] pair : connections) {
            boolean transfer = pair[0].line() != pair[1].line();
            Color base = transfer ? Color.WHITE : Color.web(pair[0].color());
            double opacity = dim ? 0.25 : (transfer ? 0.6 : 1.0);
            g.setStroke(base.deriveColor(0, 1, 1, opacity));
            g.setLineWidth(transfer ? 2 : Math.max(3, 5 * scale.get()));
            g.setLineDashes(transfer ? new double[]{5, 4} : (double[]) null);
            g.strokeLine(screenX(pair[0]), screenY(pair[0]), screenX(pair[1]), screenY(pair[1]));
        }
        g.setLineDashes((double[]) null);
    }

    /**
     * Рисует подсвеченный маршрут с учётом прогресса анимации.
     *
     * @param g контекст рисования
     */
    private void drawRoute(GraphicsContext g) {
        if (route.size() < 2) {
            return;
        }
        double remaining = routeLength() * progress.get();
        g.setLineWidth(Math.max(6, 9 * scale.get()));
        for (int i = 1; i < route.size() && remaining > 0; i++) {
            Station a = route.get(i - 1);
            Station b = route.get(i);
            double length = Math.hypot(b.x() - a.x(), b.y() - a.y());
            double part = length == 0 ? 1 : Math.min(1, remaining / length);
            g.setStroke(a.line() == b.line() ? Color.web(a.color()) : Color.WHITE);
            g.strokeLine(screenX(a), screenY(a),
                    screenX(a) + (screenX(b) - screenX(a)) * part,
                    screenY(a) + (screenY(b) - screenY(a)) * part);
            remaining -= length;
        }
    }

    /**
     * Считает длину маршрута в координатах схемы.
     *
     * @return суммарная длина отрезков
     */
    private double routeLength() {
        double total = 0;
        for (int i = 1; i < route.size(); i++) {
            total += Math.hypot(route.get(i).x() - route.get(i - 1).x(),
                    route.get(i).y() - route.get(i - 1).y());
        }
        return total;
    }

    /**
     * Рисует все станции и метки начала и конца.
     *
     * @param g контекст рисования
     */
    private void drawStations(GraphicsContext g) {
        Set<Station> onRoute = new HashSet<>(route);
        for (Station s : graph.getStations()) {
            drawStation(g, s, onRoute.contains(s));
        }
        if (start != null) {
            drawPin(g, start, "A");
        }
        if (end != null) {
            drawPin(g, end, "B");
        }
    }

    /**
     * Рисует одну станцию.
     *
     * @param g       контекст рисования
     * @param s       станция
     * @param onRoute true, если станция лежит на маршруте
     */
    private void drawStation(GraphicsContext g, Station s, boolean onRoute) {
        double radius = clamp(5 * scale.get(), 3.5, 7) + (onRoute ? 2 : 0);
        double opacity = !route.isEmpty() && !onRoute ? 0.35 : 1.0;
        double x = screenX(s);
        double y = screenY(s);
        g.setFill(onRoute ? Color.WHITE : BACKGROUND);
        g.setStroke(Color.web(s.color()).deriveColor(0, 1, 1, opacity));
        g.setLineWidth(2.5);
        g.fillOval(x - radius, y - radius, 2 * radius, 2 * radius);
        g.strokeOval(x - radius, y - radius, 2 * radius, 2 * radius);
        if (s.equals(hovered)) {
            g.setStroke(Color.WHITE);
            g.setLineWidth(1.5);
            g.strokeOval(x - radius - 4, y - radius - 4, 2 * radius + 8, 2 * radius + 8);
        }
    }

    /**
     * Рисует круглую метку с буквой на станции отправления или назначения.
     *
     * @param g      контекст рисования
     * @param s      станция
     * @param letter буква метки
     */
    private void drawPin(GraphicsContext g, Station s, String letter) {
        double x = screenX(s);
        double y = screenY(s);
        g.setFill(Color.web(s.color()));
        g.setStroke(Color.WHITE);
        g.setLineWidth(3);
        g.fillOval(x - 12, y - 12, 24, 24);
        g.strokeOval(x - 12, y - 12, 24, 24);
        g.setFill(Color.WHITE);
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 12));
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText(letter, x, y + 4);
        g.setTextAlign(TextAlignment.LEFT);
    }

    /**
     * Рисует подписи станций, которые нужно показывать.
     *
     * @param g контекст рисования
     */
    private void drawLabels(GraphicsContext g) {
        Set<Station> onRoute = new HashSet<>(route);
        g.setFont(Font.font("Segoe UI", 11));
        g.setTextAlign(TextAlignment.LEFT);
        for (Station s : graph.getStations()) {
            boolean show = scale.get() >= LABEL_SCALE || onRoute.contains(s)
                    || s.equals(hovered) || s.equals(start) || s.equals(end);
            if (show) {
                drawLabel(g, s);
            }
        }
    }

    /**
     * Рисует название станции с обводкой для читаемости.
     *
     * @param g контекст рисования
     * @param s станция
     */
    private void drawLabel(GraphicsContext g, Station s) {
        double x = screenX(s) + 14;
        double y = screenY(s) + 4;
        g.setLineWidth(3);
        g.setStroke(BACKGROUND);
        g.strokeText(s.name(), x, y);
        g.setFill(LABEL_COLOR);
        g.fillText(s.name(), x, y);
    }
}