// GameEngine.java (изменённые части)
package roulette.server;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import roulette.server.cockroach.CockroachRaceGame;
import roulette.server.cockroach.Cockroach;

public class GameEngine {
    private final UserManager userManager;
    private final Map<String, ClientHandler> clientHandlers = new ConcurrentHashMap<>();
    private final List<Bet> allBets = new CopyOnWriteArrayList<>();
    private final AtomicBoolean bettingOpen = new AtomicBoolean(true);
    private int lastSpinNumber = -1;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);
    private final Random random = new Random();
    private final CockroachRaceGame cockroachRaceGame;

    public GameEngine(UserManager userManager) {
        this.userManager = userManager;
        this.cockroachRaceGame = new CockroachRaceGame(this);
        startRoundLoop();
        startCockroachRaceScheduler();
    }

    private void startRoundLoop() {
        // Рулетка запускается каждые 20 секунд

        scheduler.scheduleAtFixedRate(() -> {
            try {
                bettingOpen.set(false);
                broadcastGameState();

                int spinNumber = random.nextInt(37);
                lastSpinNumber = spinNumber;
                System.out.println("Spin result: " + spinNumber);

                for (ClientHandler ch : clientHandlers.values()) {
                    ch.sendSpinResult(spinNumber);
                }

                processWinnings(spinNumber);
                allBets.clear();

                bettingOpen.set(true);
                broadcastGameState();

                for (ClientHandler ch : clientHandlers.values()) {
                    ch.sendRoundStart();
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, 0, 20, TimeUnit.SECONDS);
    }

    private void startCockroachRaceScheduler() {
        // Тараканьи бега запускаются каждые 2 минуты (120 секунд)
        scheduler.scheduleAtFixedRate(() -> {
            try {
                System.out.println("Starting new cockroach race...");
                cockroachRaceGame.startRace();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }, 0, 2, TimeUnit.MINUTES);
    }

    private void processWinnings(int winningNumber) {
        for (Bet bet : allBets) {
            int winAmount = 0;
            String type = bet.getType();
            
            if ("number".equals(type)) {
                if (bet.getValue() == winningNumber) {
                    winAmount = bet.getAmount() * 36;
                }
            } else if ("red".equals(type)) {
                if (isRed(winningNumber)) winAmount = bet.getAmount() * 2;
            } else if ("black".equals(type)) {
                if (isBlack(winningNumber)) winAmount = bet.getAmount() * 2;
            } else if ("even".equals(type)) {
                if (winningNumber != 0 && winningNumber % 2 == 0) winAmount = bet.getAmount() * 2;
            } else if ("odd".equals(type)) {
                if (winningNumber % 2 != 0) winAmount = bet.getAmount() * 2;
            }

            if (winAmount > 0) {
                String player = bet.getPlayerName();
                int currentBalance = userManager.getBalance(player);
                userManager.updateBalance(player, currentBalance + winAmount);
            }
        }
        broadcastGameState();
    }

    private boolean isRed(int number) {
        int[] redNumbers = {1, 3, 5, 7, 9, 12, 14, 16, 18, 19, 21, 23, 25, 27, 30, 32, 34, 36};
        for (int r : redNumbers) if (r == number) return true;
        return false;
    }

    private boolean isBlack(int number) {
        return number != 0 && !isRed(number);
    }

    public boolean placeBet(Bet bet) {
        if (!bettingOpen.get()) return false;
        String player = bet.getPlayerName();
        int currentBalance = userManager.getBalance(player);
        if (currentBalance >= bet.getAmount()) {
            userManager.updateBalance(player, currentBalance - bet.getAmount());
            allBets.add(bet);
            broadcastGameState();
            return true;
        }
        return false;
    }

    public void registerClient(String username, ClientHandler handler) {
        clientHandlers.put(username, handler);
        broadcastGameState();
        handler.sendRoundStart();
    }

    public void unregisterClient(String username) {
        clientHandlers.remove(username);
    }

    public void broadcastChatMessage(String sender, String message) {
        String formattedMessage = sender + ": " + message;
        for (ClientHandler ch : clientHandlers.values()) {
            ch.sendChatMessage(formattedMessage);
        }
    }

    public void broadcastGameState() {
        for (Map.Entry<String, ClientHandler> entry : clientHandlers.entrySet()) {
            String username = entry.getKey();
            ClientHandler handler = entry.getValue();
            int balance = userManager.getBalance(username);
            GameState state = new GameState(balance, new ArrayList<>(allBets), lastSpinNumber, bettingOpen.get());
            handler.sendGameState(state);
        }
    }

    public void broadcastCockroachRoutes(List<Cockroach> cockroaches) {
        for (ClientHandler ch : clientHandlers.values()) {
            ClientHandler.sendCockroachRoutes(ch, cockroaches);
        }
    }

    public void broadcastCockroachPositions(List<Cockroach> cockroaches) {
        for (ClientHandler ch : clientHandlers.values()) {
            ch.sendCockroachPositions(cockroaches);
        }
    }

    public void startCockroachRace() {
        if (!cockroachRaceGame.isRaceInProgress()) {
            cockroachRaceGame.startRace();
        }
    }

    public UserManager getUserManager() { return userManager; }
}