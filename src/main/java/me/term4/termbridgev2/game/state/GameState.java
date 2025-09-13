package me.term4.termbridgev2.game.state;

import me.term4.termbridgev2.game.Game;

/**
 * Abstract base class for game states.
 */
public abstract class GameState {
    /**
     * Called when the state is initialized.
     *
     * @param game The game instance
     */
    public abstract void onStart(Game game);

    /**
     * Called when the state is ending.
     *
     * @param game The game instance
     */
    public abstract void onEnd(Game game);
}