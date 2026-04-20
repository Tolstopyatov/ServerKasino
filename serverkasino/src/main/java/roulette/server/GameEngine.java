package roulette.server;

import roulette.server.cockroach.Cockroach;
import roulette.server.cockroach.CockroachRaceGame;
import roulette.server.cockroach.TarakanBet;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class GameEngine {
    private final UserManager userManager;
    private final Map<String, ClientHandler> clientHandlers = new ConcurrentHashMap<>();

    // Рулетка
    private final List<Bet> allBets = new CopyOnWriteArrayList<>();
    private final AtomicBoolean bettingOpen = new AtomicBoolean(true);
    private int lastSpinNumber = -1;

    // Тараканьи бега
    private final CockroachRaceGame cockroachRaceGame;
    private final List<TarakanBet> tarakanBets = new CopyOnWriteArrayList<>();
    private volatile boolean tarakanBettingOpen = false;
    private ScheduledFuture<?> tarakanBettingTask;
    private ScheduledFuture<?> tarakanRaceCycleTask;

    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(4);
    private final Random random = new Random();

    public GameEngine(UserManager userManager) {
        this.userManager = userManager;
        this.cockroachRaceGame = new CockroachRaceGame(this);
        cockroachRaceGame.setFinishListener(this::onCockroachRaceFinished);

        startRoundLoop();
        startCockroachRaceCycle();
    }

    // --------------------- Рулетка ---------------------
    private void startRoundLoop() {
        scheduler.scheduleAtFixedRate(() -> {
            try {
                bettingOpen.set(false);
                broadcastGameState();

                int spinNumber = random.nextInt(37);
                lastSpinNumber = spinNumber;
                System.out.println("Рулетка: " + spinNumber);

                for (ClientHandler ch : clientHandlers.values()) {
                    ch.sendSpinResult(spinNumber);
                }

                processRouletteWinnings(spinNumber);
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

    private void processRouletteWinnings(int winningNumber) {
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

    // --------------------- Тараканьи бега ---------------------
    private void startCockroachRaceCycle() {
        tarakanRaceCycleTask = scheduler.scheduleAtFixedRate(() -> {
            startTarakanBettingPhase();
        }, 0, 1, TimeUnit.MINUTES);
    }

    private void startTarakanBettingPhase() {
        tarakanBettingOpen = true;
        tarakanBets.clear();

        broadcastMessage("tarakan_betting_start", "Ставки на тараканов открыты! 30 секунд.");

        tarakanBettingTask = scheduler.schedule(() -> {
            tarakanBettingOpen = false;
            broadcastMessage("tarakan_betting_closed", "Ставки закрыты. Забег начинается!");
            startCockroachRace();
        }, 30, TimeUnit.SECONDS);
    }

    public void startCockroachRace() {
        cockroachRaceGame.startRace();
    }

    private void onCockroachRaceFinished(int winnerId) {
        System.out.println("Тараканий забег завершён! Победитель: таракан №" + winnerId);
        processTarakanWinnings(winnerId);
        broadcastRaceWinner(winnerId);
        tarakanBets.clear();
    }

    private void processTarakanWinnings(int winnerId) {
        for (TarakanBet bet : tarakanBets) {
            if (bet.getTarakanId() == winnerId) {
                int winAmount = bet.getAmount() * 5; // Коэффициент 5x
                String player = bet.getPlayerName();
                int currentBalance = userManager.getBalance(player);
                userManager.updateBalance(player, currentBalance + winAmount);
            }
        }
        broadcastGameState();
    }

    public boolean placeTarakanBet(String playerName, int tarakanId, int amount) {
        if (!tarakanBettingOpen || cockroachRaceGame.isRaceInProgress()) {
            return false;
        }
        int currentBalance = userManager.getBalance(playerName);
        if (currentBalance < amount) {
            return false;
        }
        userManager.updateBalance(playerName, currentBalance - amount);
        tarakanBets.add(new TarakanBet(playerName, tarakanId, amount));
        broadcastGameState();
        return true;
    }

    private void broadcastRaceWinner(int winnerId) {
        for (ClientHandler ch : clientHandlers.values()) {
            ch.sendRaceWinner(winnerId);
        }
    }

    private void broadcastMessage(String type, String message) {
        for (ClientHandler ch : clientHandlers.values()) {
            ch.sendMessage(type, message);
        }
    }

    // --------------------- Общие методы ---------------------
    public void registerClient(String username, ClientHandler handler) {
        clientHandlers.put(username, handler);
        broadcastGameState();
        handler.sendRoundStart();
    }

    public void unregisterClient(String username) {
        clientHandlers.remove(username);
    }

    public void broadcastChatMessage(String sender, String message) {
        String formatted = sender + ": " + message;
        for (ClientHandler ch : clientHandlers.values()) {
            ch.sendChatMessage(formatted);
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

    public UserManager getUserManager() {
        return userManager;
    }
}