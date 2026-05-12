package me.rexsystems.rextokenx.common;

/**
 * Represents a single entry in the token leaderboard.
 *
 * @param username the player's last known username
 * @param tokens   the player's token balance
 */
public record TopEntry(String username, long tokens) {
}
