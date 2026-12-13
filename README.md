# metro-spb

Настольное Java-приложение для поиска кратчайшего по времени маршрута в метрополитене Санкт-Петербурга.

Приложение представляет транспортную сеть метро в виде взвешенного неориентированного графа: станции являются вершинами, а перегоны и пересадки — рёбрами. Весом ребра считается время перемещения в минутах. Для поиска маршрута используется алгоритм Дейкстры.

javadoс: http://localhost:63342/metro-spb/build/docs/javadoc/index.html?_ijt=gl2o7jcmq0729ekhrkeh8ucihv&_ij_reload=RELOAD_ON_SAVE


## Технологии

- Java 16
- JavaFX 17.0.2
- Gradle
- Apache Log4j 2
- JUnit 5
- Gradle Shadow Plugin

## Как скачать проект

### Через браузер

1. Откройте главную страницу репозитория.
2. Нажмите зелёную кнопку **Code**.
3. Выберите **Download ZIP**.
4. Распакуйте архив в удобную папку.
5. Откройте распакованную папку в IntelliJ IDEA.

### Через Git

Выполните в терминале:

```bash
git clone [https://github.com/lsgazrazlpgplr/---.git](https://github.com/lsgazrazlpgplr/---.git)
cd ---
```

## Как открыть проект в IntelliJ IDEA

1. Откройте IntelliJ IDEA.
2. Выберите **File → Open**.
3. Укажите папку проекта.
4. Дождитесь завершения загрузки Gradle-проекта.
5. Убедитесь, что в настройках проекта выбран JDK 16 или новее.

## Как запустить приложение

### Через IntelliJ IDEA

1. Откройте файл `src/main/java/ru/metro/Launcher.java`.
2. Нажмите зелёную кнопку запуска рядом с методом `main`.
3. Дождитесь открытия окна приложения.

### Через Gradle

В терминале в корневой папке проекта выполните:

```bash
./gradlew run
```

Для Windows:

```powershell
.\gradlew.bat run
```

## Как собрать исполняемый JAR

Для сборки автономного JAR-файла выполните:

```bash
./gradlew shadowJar
```

Для Windows:

```powershell
.\gradlew.bat shadowJar
```

После успешной сборки JAR-файл появится в папке:

```text
build/libs/
```

Запуск JAR-файла:

```bash
java -jar build/libs/metro-spb-1.0-all.jar
```

Для Windows:

```powershell
java -jar build/libs/metro-spb-1.0-all.jar
```

## Как запустить тесты

Для запуска модульных тестов выполните:

```bash
./gradlew test
```

Для Windows:

```powershell
.\gradlew.bat test
```

Для повторного запуска всех тестов:

```bash
./gradlew test --rerun-tasks
```

Для Windows:

```powershell
.\gradlew.bat test --rerun-tasks
```

## Как сгенерировать Javadoc

Для создания HTML-документации выполните:

```bash
./gradlew javadoc
```

Для Windows:

```powershell
.\gradlew.bat javadoc
```

Документация будет создана в папке:

```text
build/docs/javadoc/index.html
```

## Структура проекта

```text
metro-spb/
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── ru/metro/
│   │   │       ├── Launcher.java
│   │   │       ├── MetroApp.java
│   │   │       ├── model/
│   │   │       │   ├── Station.java
│   │   │       │   └── Route.java
│   │   │       ├── graph/
│   │   │       │   ├── MetroDataLoader.java
│   │   │       │   ├── MetroGraph.java
│   │   │       │   └── ShortestPathFinder.java
│   │   │       ├── exception/
│   │   │       │   ├── MetroDataException.java
│   │   │       │   └── RouteNotFoundException.java
│   │   │       └── ui/
│   │   │           ├── MetroMapView.java
│   │   │           └── RouteTimelineView.java
│   │   └── resources/
│   │       ├── stations.csv
│   │       ├── edges.csv
│   │       └── style.css
│   └── test/
│       └── java/
│           └── ru/metro/graph/
│               └── ShortestPathFinderTest.java
│               └── MetroGraphValidationTest.java
├── build.gradle
└── settings.gradle
```

## Формат входных данных

Данные хранятся в CSV-файлах с разделителем `;`.

Файл `stations.csv` содержит станции:

```csv
id;name;line;lineName;color;x;y
```

Файл `edges.csv` содержит связи между станциями:

```csv
from;to;minutes;type
```

- `from` — начальная станция;
- `to` — конечная станция;
- `minutes` — время перемещения в минутах;
- `type` — тип связи: `ride` или `transfer`.

## Алгоритм работы

1. При запуске приложение загружает данные из файлов `stations.csv` и `edges.csv`.
2. Загрузчик проверяет корректность данных и создаёт граф `MetroGraph`.
3. Пользователь выбирает начальную и конечную станции.
4. Алгоритм Дейкстры вычисляет маршрут с минимальным суммарным временем.
5. Приложение отображает маршрут на схеме, время в пути, количество пересадок и перегонов.

## Журналирование

Приложение использует Apache Log4j 2. Журнал записывается в файл:

```text
logs/app.log
```

В журнал записываются запуск приложения, загрузка данных, результаты поиска маршрутов и предупреждения при некорректном вводе.

## Автор

Иванова А. И., группа ИБТС-2513.

Курсовая работа по дисциплине «Разработка защищённых сетевых приложений».
