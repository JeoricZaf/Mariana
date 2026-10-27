package com.fifthtide.model;

public record UpgradeOffer(UpgradeId id, String title, String description, int level,
                           int maxLevel, int cost, boolean affordable) {}
