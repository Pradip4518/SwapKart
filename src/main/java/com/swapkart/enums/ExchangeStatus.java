package com.swapkart.enums;

public enum ExchangeStatus {
    REQUESTED("Requested"),
    NEGOTIATING("Negotiating"),
    AGREED("Agreed"),
    MEETING_ARRANGED("Meeting Arranged"),
    COMPLETED("Completed"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled"),
    DISPUTED("Disputed");

    private final String displayName;

    ExchangeStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == REJECTED || this == CANCELLED;
    }

    public boolean isActiveReservation() {
        return this == AGREED || this == MEETING_ARRANGED || this == DISPUTED;
    }
}
