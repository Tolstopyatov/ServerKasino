// GameEngine.java (изменённые части)
package roulette.server;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class GameEngine {
    private final UserManager userManager;
    private final Map<String, ClientHandler> clientHandlers = new ConcurrentHashMap<>();
    private final List<Bet> allBets = new CopyOnWriteArrayList<>();
    private final AtomicBoolean bettingOpen = new AtomicBoolean(true);
    private int lastSpinNumber = -1;
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);
    private final Random random = new Random();

    public GameEngine(UserManager userManager) {
        this.userManager = userManager;
        startRoundLoop();
    }

    private void startRoundLoop() {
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

    private void processWinnings(int winningNumber) {
        for (Bet bet : allBets) {
            if ("number".equals(bet.getType()) && bet.getValue() == winningNumber) {
                int winAmount = bet.getAmount() * 35;
                String player = bet.getPlayerName();
                int currentBalance = userManager.getBalance(player);
                userManager.updateBalance(player, currentBalance + winAmount);
            } else {
                // Проигрыш – деньги уже списаны при ставке, ничего не делаем
            }
        }
        broadcastGameState();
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

    public void broadcastGameState() {
        for (Map.Entry<String, ClientHandler> entry : clientHandlers.entrySet()) {
            String username = entry.getKey();
            ClientHandler handler = entry.getValue();
            int balance = userManager.getBalance(username);
            GameState state = new GameState(balance, new ArrayList<>(allBets), lastSpinNumber, bettingOpen.get());
            handler.sendGameState(state);
        }
    }

    public UserManager getUserManager() { return userManager; }
}