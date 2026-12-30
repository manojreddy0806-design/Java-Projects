package com.manoj.catalog.products;

public enum Category {
    PHONES("Phones"),
    CASES("Cases"),
    CHARGERS("Chargers"),
    AUDIO("Audio");

    private final String label;

    Category(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
