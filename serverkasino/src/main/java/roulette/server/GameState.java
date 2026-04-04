package roulette.server;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class GameState {
    private int balance;                 // баланс конкретного клиента (заполняется индивидуально)
    private List<Bet> allBets = new CopyOnWriteArrayList<>();
    private int lastSpinNumber = -1;
    private boolean bettingOpen = true;

    public GameState() {}

    public GameState(int balance, List<Bet> allBets, int lastSpinNumber, boolean bettingOpen) {
        this.balance = balance;
        this.allBets = allBets;
        this.lastSpinNumber = lastSpinNumber;
        this.bettingOpen = bettingOpen;
    }

    public int getBalance() { return balance; }
    public void setBalance(int balance) { this.balance = balance; }
    public List<Bet> getAllBets() { return allBets; }
    public void setAllBets(List<Bet> allBets) { this.allBets = allBets; }
    public int getLastSpinNumber() { return lastSpinNumber; }
    public void setLastSpinNumber(int lastSpinNumber) { this.lastSpinNumber = lastSpinNumber; }
    public boolean isBettingOpen() { return bettingOpen; }
    public void setBettingOpen(boolean bettingOpen) { this.bettingOpen = bettingOpen; }
}