package roulette.server.cockroach;

import roulette.server.ClientHandler;
import roulette.server.GameEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class CockroachRaceGame {
    private final GameEngine gameEngine;
    public final List<Cockroach> cockroaches;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private final Random random = new Random();
    private boolean raceInProgress = false;

    private static final double TRACK_WIDTH = 800; // Ширина трассы
    private static final double TRACK_HEIGHT = 600; // Высота трассы
    private static final int NUM_COCKROACHES = 5;
    private static final double MIN_SPEED = 50; // pixels/second
    private static final double MAX_SPEED = 100; // pixels/second
    private static final double WAYPOINT_DISTANCE = 50; // Расстояние между точками маршрута

    public CockroachRaceGame(GameEngine gameEngine) {
        this.gameEngine = gameEngine;
        this.cockroaches = new ArrayList<>();
        initializeCockroaches();
    }

    private void initializeCockroaches() {
        for (int i = 0; i < NUM_COCKROACHES; i++) {
            double startX = 0; // Все начинают с левого края
            double startY = (TRACK_HEIGHT / (NUM_COCKROACHES + 1)) * (i + 1); // Распределяем по высоте
            double speed = MIN_SPEED + (MAX_SPEED - MIN_SPEED) * random.nextDouble();
            cockroaches.add(new Cockroach("Cockroach_" + (i + 1), startX, startY, speed));
        }
    }

    public void startRace() {
        if (raceInProgress) return;
        raceInProgress = true;
        System.out.println("Cockroach Race started!");

        // Генерируем маршруты для всех тараканов
        for (Cockroach c : cockroaches) {
            c.setRoute(generateRandomRoute(c.getX(), c.getY()));
            c.setFinished(false);
            c.currentRoutePointIndex = 0;
        }

        // Отправляем начальные маршруты клиентам
        broadcastCockroachRoutes();

        // Запускаем обновление позиций
        scheduler.scheduleAtFixedRate(this::updateRace, 0, 50, TimeUnit.MILLISECONDS); // Обновляем 20 раз в секунду
    }

    private List<Cockroach.Point> generateRandomRoute(double startX, double startY) {
        List<Cockroach.Point> route = new ArrayList<>();
        route.add(new Cockroach.Point(startX, startY));

        double currentX = startX;
        double currentY = startY;

        while (currentX < TRACK_WIDTH) {
            // Двигаемся вправо, с небольшими отклонениями вверх/вниз
            currentX += WAYPOINT_DISTANCE + random.nextDouble() * WAYPOINT_DISTANCE;
            currentY += (random.nextDouble() - 0.5) * WAYPOINT_DISTANCE; // Отклонение +/- WAYPOINT_DISTANCE/2

            // Ограничиваем Y в пределах трассы
            currentY = Math.max(0, Math.min(TRACK_HEIGHT, currentY));

            route.add(new Cockroach.Point(currentX, currentY));
        }
        // Убедимся, что конечная точка находится на правом краю
        route.add(new Cockroach.Point(TRACK_WIDTH, currentY));
        return route;
    }

    private void updateRace() {
        double deltaTime = 0.05; // 50 ms update interval
        boolean allFinished = true;

        for (Cockroach c : cockroaches) {
            if (!c.isFinished()) {
                c.updatePosition(deltaTime);
                allFinished = false;
            }
        }

        broadcastCockroachPositions();

        if (allFinished) {
            stopRace();
            System.out.println("Cockroach Race finished!");
            // Определить победителя и отправить результат
            // TODO: Implement winner determination and result broadcast
        }
    }

    private void stopRace() {
        raceInProgress = false;
        scheduler.shutdownNow(); // Останавливаем все запланированные задачи
        // Пересоздаем scheduler для следующего забега
        // scheduler = Executors.newScheduledThreadPool(1);
    }

    private void broadcastCockroachRoutes() {
        // Отправляем начальные маршруты всем клиентам
        gameEngine.broadcastCockroachRoutes(cockroaches);
    }

    private void broadcastCockroachPositions() {
        // Отправляем текущие позиции всем клиентам
        gameEngine.broadcastCockroachPositions(cockroaches);
    }

    public List<Cockroach> getCockroaches() {
        return cockroaches;
    }

    public boolean isRaceInProgress() {
        return raceInProgress;
    }
}
