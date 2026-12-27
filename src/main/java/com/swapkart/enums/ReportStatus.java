package com.swapkart.enums;

public enum ReportStatus {
    OPEN("Open"),
    INVESTIGATING("Investigating"),
    RESOLVED("Resolved"),
    DISMISSED("Dismissed");

    private final String displayName;

    ReportStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
