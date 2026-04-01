package me.rexsystems.rextokenx.spigot.model;

import java.io.Serializable;
import java.util.List;

public class ShopItem implements Serializable {
    private static final long serialVersionUID = 1L;
    
    private String id;
    private String name;
    private List<String> description;
    private long cost;
    private List<String> commands;
    private int slot;
    private String material;

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public List<String> getDescription() { return description; }
    public void setDescription(List<String> description) { this.description = description; }

    public long getCost() { return cost; }
    public void setCost(long cost) { this.cost = cost; }

    public List<String> getCommands() { return commands; }
    public void setCommands(List<String> commands) { this.commands = commands; }

    public int getSlot() { return slot; }
    public void setSlot(int slot) { this.slot = slot; }

    public String getMaterial() { return material; }
    public void setMaterial(String material) { this.material = material; }
}
