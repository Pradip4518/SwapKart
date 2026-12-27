package com.swapkart.enums;

public enum ProductStatus {
    AVAILABLE("Available"),
    RESERVED("Reserved"),
    EXCHANGED("Exchanged"),
    INACTIVE("Inactive");

    private final String displayName;

    ProductStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
