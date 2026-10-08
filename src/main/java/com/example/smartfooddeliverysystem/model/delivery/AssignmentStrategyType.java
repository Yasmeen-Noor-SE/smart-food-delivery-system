package com.example.smartfooddeliverysystem.model.delivery;

public enum AssignmentStrategyType {
    NEAREST("Nearest Driver"), FASTEST("Fastest Driver");
    private final String displayName;
    AssignmentStrategyType(String displayName) { this.displayName = displayName; }
    public String getDisplayName() { return displayName; }
    public DriverSelectionStrategy createStrategy() {
        return this == NEAREST ? new NearestDriverStrategy() : new FastestDriverStrategy();
    }
}
