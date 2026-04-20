package roulette.server.cockroach;

public class TarakanBet {
    private String playerName;
    private int tarakanId;
    private int amount;

    public TarakanBet() {}

    public TarakanBet(String playerName, int tarakanId, int amount) {
        this.playerName = playerName;
        this.tarakanId = tarakanId;
        this.amount = amount;
    }

    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    public int getTarakanId() { return tarakanId; }
    public void setTarakanId(int tarakanId) { this.tarakanId = tarakanId; }
    public int getAmount() { return amount; }
    public void setAmount(int amount) { this.amount = amount; }
}