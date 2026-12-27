package com.swapkart.enums;

public enum CashDirection {
    NONE("No Cash Adjustment"),
    PAY("Requester Pays"),
    RECEIVE("Requester Receives");

    private final String displayName;

    CashDirection(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
