// UserManager.java
package roulette.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.io.*;
import java.lang.reflect.Type;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class UserManager {
    private final Map<String, User> users = new ConcurrentHashMap<>();
    private final String dataFile = "users.json";
    private final Gson gson = new GsonBuilder().setPrettyPrinting().create();

    public UserManager() {
        loadUsers();
    }

    private void loadUsers() {
        File file = new File(dataFile);
        if (!file.exists()) {
            // создаём пустой файл
            saveUsers();
            return;
        }
        try (Reader reader = new FileReader(file)) {
            Type type = new TypeToken<Map<String, User>>(){}.getType();
            Map<String, User> loaded = gson.fromJson(reader, type);
            if (loaded != null) {
                users.putAll(loaded);
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void saveUsers() {
        try (Writer writer = new FileWriter(dataFile)) {
            gson.toJson(users, writer);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public synchronized boolean register(String username, String password) {
        if (users.containsKey(username)) {
            return false;
        }
        // Простейший хеш – в реальности используйте BCrypt или хотя бы SHA-256
        String hash = String.valueOf(password.hashCode());
        User newUser = new User(username, hash, 1000); // стартовый баланс
        users.put(username, newUser);
        saveUsers();
        return true;
    }

    public synchronized User login(String username, String password) {
        User user = users.get(username);
        if (user == null) return null;
        String hash = String.valueOf(password.hashCode());
        if (user.getPasswordHash().equals(hash)) {
            return user;
        }
        return null;
    }

    public synchronized void updateBalance(String username, int newBalance) {
        User user = users.get(username);
        if (user != null) {
            user.setBalance(newBalance);
            saveUsers();
        }
    }

    public int getBalance(String username) {
        User user = users.get(username);
        return user == null ? 0 : user.getBalance();
    }
}