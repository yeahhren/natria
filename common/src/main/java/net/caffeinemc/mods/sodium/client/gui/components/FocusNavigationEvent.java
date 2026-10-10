package net.caffeinemc.mods.sodium.client.gui.components;

public interface FocusNavigationEvent {
    boolean forward();

    record TabNavigation(boolean forward) implements FocusNavigationEvent {
    }

    record ArrowNavigation(Direction direction) implements FocusNavigationEvent {
        @Override
        public boolean forward() {
            return this.direction == Direction.DOWN || this.direction == Direction.RIGHT;
        }
    }

    enum Direction {
        UP,
        DOWN,
        LEFT,
        RIGHT;

        public Direction getOpposite() {
            return switch (this) {
                case UP -> DOWN;
                case DOWN -> UP;
                case LEFT -> RIGHT;
                case RIGHT -> LEFT;
            };
        }
    }
}
