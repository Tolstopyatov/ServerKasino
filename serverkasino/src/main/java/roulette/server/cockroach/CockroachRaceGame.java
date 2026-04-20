package roulette.server.cockroach;

import roulette.server.GameEngine;

import java.util.*;
import java.util.concurrent.*;

public class CockroachRaceGame {
    private final GameEngine gameEngine;
    private final List<Cockroach> cockroaches;
    private ScheduledExecutorService updateScheduler;
    private ScheduledFuture<?> updateTask;
    private final Random random = new Random();
    private boolean raceInProgress = false;
    private Integer winnerId = null;
    private RaceFinishListener finishListener;

    private static final double TRACK_WIDTH = 800;
    private static final double TRACK_HEIGHT = 400;
    private static final int NUM_COCKROACHES = 6;
    private static final double MIN_SPEED = 50;
    private static final double MAX_SPEED = 100;
    private static final double WAYPOINT_DISTANCE = 50;

    public interface RaceFinishListener {
        void onRaceFinished(int winnerId);
    }

    public CockroachRaceGame(GameEngine gameEngine) {
        this.gameEngine = gameEngine;
        this.cockroaches = new ArrayList<>();
        initializeCockroaches();
    }

    private void initializeCockroaches() {
        cockroaches.clear();
        for (int i = 1; i <= NUM_COCKROACHES; i++) {
            double startY = (TRACK_HEIGHT / (NUM_COCKROACHES + 1)) * i;
            double speed = MIN_SPEED + (MAX_SPEED - MIN_SPEED) * random.nextDouble();
            cockroaches.add(new Cockroach(String.valueOf(i), 0, startY, speed));
        }
    }

    public void setFinishListener(RaceFinishListener listener) {
        this.finishListener = listener;
    }

    public synchronized void startRace() {
        if (raceInProgress) return;

        initializeCockroaches();
        winnerId = null;
        raceInProgress = true;

        for (Cockroach c : cockroaches) {
            c.setRoute(generateRandomRoute(c.getX(), c.getY()));
            c.setFinished(false);
            c.setCurrentRoutePointIndex(0);
        }
        gameEngine.broadcastCockroachRoutes(cockroaches);

        updateScheduler = Executors.newSingleThreadScheduledExecutor();
        updateTask = updateScheduler.scheduleAtFixedRate(this::updateRace, 0, 50, TimeUnit.MILLISECONDS);
    }

    private List<Cockroach.Point> generateRandomRoute(double startX, double startY) {
        List<Cockroach.Point> route = new ArrayList<>();
        route.add(new Cockroach.Point(startX, startY));

        double currentX = startX;
        double currentY = startY;

        while (currentX < TRACK_WIDTH) {
            currentX += WAYPOINT_DISTANCE + random.nextDouble() * WAYPOINT_DISTANCE;
            currentY += (random.nextDouble() - 0.5) * WAYPOINT_DISTANCE;
            currentY = Math.max(10, Math.min(TRACK_HEIGHT - 10, currentY));
            route.add(new Cockroach.Point(currentX, currentY));
        }
        route.add(new Cockroach.Point(TRACK_WIDTH, currentY));
        return route;
    }

    private void updateRace() {
        double deltaTime = 0.05;
        boolean allFinished = true;

        synchronized (this) {
            for (Cockroach c : cockroaches) {
                if (!c.isFinished()) {
                    c.updatePosition(deltaTime);
                    if (c.isFinished() && winnerId == null) {
                        winnerId = Integer.parseInt(c.getId());
                    }
                    allFinished = false;
                }
            }

            gameEngine.broadcastCockroachPositions(cockroaches);

            if (allFinished) {
                stopRace();
                if (finishListener != null && winnerId != null) {
                    finishListener.onRaceFinished(winnerId);
                }
            }
        }
    }

    private synchronized void stopRace() {
        if (updateTask != null) {
            updateTask.cancel(false);
            updateTask = null;
        }
        if (updateScheduler != null) {
            updateScheduler.shutdownNow();
            updateScheduler = null;
        }
        raceInProgress = false;
    }

    public boolean isRaceInProgress() {
        return raceInProgress;
    }

    public List<Cockroach> getCockroaches() {
        return cockroaches;
    }
}