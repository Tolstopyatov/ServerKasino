// User.java
package roulette.server;

public class User {
    private String username;
    private String passwordHash; // в реальном проекте хешируйте пароль
    private int balance;

    public User() {}

    public User(String username, String passwordHash, int balance) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.balance = balance;
    }

    // Getters and setters
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public int getBalance() { return balance; }
    public void setBalance(int balance) { this.balance = balance; }
}