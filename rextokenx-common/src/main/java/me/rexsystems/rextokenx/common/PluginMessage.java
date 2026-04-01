package me.rexsystems.rextokenx.common;

import java.util.UUID;

public class PluginMessage {
    private String action;
    private UUID playerId;
    private long amount;
    private String data;
    
    public PluginMessage(String action, UUID playerId, long amount) {
        this.action = action;
        this.playerId = playerId;
        this.amount = amount;
    }
    
    public String getAction() { return action; }
    public UUID getPlayerId() { return playerId; }
    public long getAmount() { return amount; }
    public String getData() { return data; }
    public void setData(String data) { this.data = data; }
}
