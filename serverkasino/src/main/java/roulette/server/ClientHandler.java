package roulette.server;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.reflect.TypeToken;
import roulette.server.cockroach.Cockroach;

import java.io.*;
import java.net.Socket;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;

public class ClientHandler implements Runnable {
    private final Socket socket;
    private final GameEngine gameEngine;
    private final UserManager userManager;
    private final Gson gson = new Gson();
    private PrintWriter out;
    private BufferedReader in;
    private String authenticatedUser = null;
    private boolean authenticated = false;

    public ClientHandler(Socket socket, GameEngine gameEngine) {
        this.socket = socket;
        this.gameEngine = gameEngine;
        this.userManager = gameEngine.getUserManager();
    }

    @Override
    public void run() {
        try {
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            out = new PrintWriter(socket.getOutputStream(), true);

            String line;
            while ((line = in.readLine()) != null) {
                Message msg = gson.fromJson(line, Message.class);
                if (msg == null) continue;

                switch (msg.getType()) {
                    case "register":
                        handleRegister(msg.getData());
                        break;
                    case "login":
                        handleLogin(msg.getData());
                        break;
                    case "place_bet":
                        if (authenticated) {
                            Bet bet = gson.fromJson(gson.toJson(msg.getData()), Bet.class);
                            if (bet != null && authenticatedUser.equals(bet.getPlayerName())) {
                                gameEngine.placeBet(bet);
                            }
                        } else {
                            sendError("Not authenticated");
                        }
                        break;
                    case "place_tarakan_bet":
                        if (authenticated) {
                            JsonObject data = gson.toJsonTree(msg.getData()).getAsJsonObject();
                            int tarakanId = data.get("tarakanId").getAsInt();
                            int amount = data.get("amount").getAsInt();
                            boolean success = gameEngine.placeTarakanBet(authenticatedUser, tarakanId, amount);
                            if (!success) {
                                sendError("Не удалось разместить ставку на таракана");
                            }
                        } else {
                            sendError("Not authenticated");
                        }
                        break;
                    case "chat_message":
                        if (authenticated) {
                            String chatMsg = (String) msg.getData();
                            gameEngine.broadcastChatMessage(authenticatedUser, chatMsg);
                        }
                        break;
                    case "start_cockroach_race":
                        if (authenticated) {
                            gameEngine.startCockroachRace();
                        }
                        break;
                    default:
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        } finally {
            if (authenticatedUser != null) {
                gameEngine.unregisterClient(authenticatedUser);
            }
            try { socket.close(); } catch (IOException e) {}
        }
    }

    private void handleRegister(Object data) {
        LoginData ld = gson.fromJson(gson.toJson(data), LoginData.class);
        boolean success = userManager.register(ld.username, ld.password);
        if (success) {
            sendMessage("register_result", "success");
        } else {
            sendMessage("register_result", "User already exists");
        }
    }

    private void handleLogin(Object data) {
        LoginData ld = gson.fromJson(gson.toJson(data), LoginData.class);
        User user = userManager.login(ld.username, ld.password);
        if (user != null) {
            authenticated = true;
            authenticatedUser = user.getUsername();
            gameEngine.registerClient(authenticatedUser, this);
            sendMessage("login_result", "success");
            gameEngine.broadcastGameState();
        } else {
            sendMessage("login_result", "Invalid credentials");
        }
    }

    public void sendMessage(String type, Object data) {
        Message msg = new Message(type, data);
        out.println(gson.toJson(msg));
    }

    private void sendError(String error) {
        sendMessage("error", error);
    }

    public void sendGameState(GameState state) {
        if (authenticated) {
            sendMessage("update_state", state);
        }
    }

    public void sendSpinResult(int number) {
        if (authenticated) {
            sendMessage("spin_result", new SpinResultData(number));
        }
    }

    public void sendRoundStart() {
        if (authenticated) {
            sendMessage("round_start", "Betting opened");
        }
    }

    public void sendChatMessage(String message) {
        if (authenticated) {
            sendMessage("chat_message", message);
        }
    }

    public void sendRaceWinner(int winnerId) {
        if (authenticated) {
            sendMessage("race_result", Map.of("winnerId", winnerId));
        }
    }

    public static void sendCockroachRoutes(ClientHandler clientHandler, List<Cockroach> cockroaches) {
        if (clientHandler.authenticated) {
            clientHandler.sendMessage("cockroach_routes", cockroaches);
        }
    }

    public void sendCockroachPositions(List<Cockroach> cockroaches) {
        if (authenticated) {
            sendMessage("cockroach_positions", cockroaches);
        }
    }

    private static class LoginData {
        String username;
        String password;
    }

    private static class SpinResultData {
        int number;
        SpinResultData(int number) { this.number = number; }
    }
}