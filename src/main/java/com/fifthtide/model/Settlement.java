package com.fifthtide.model;

import java.util.List;

public record Settlement(boolean success, List<Fish> reservedFish, List<Fish> soldFish,
                         int foodReserved, int foodRequired, int saleIncome, int balance) {
    public Settlement {
        reservedFish = List.copyOf(reservedFish);
        soldFish = List.copyOf(soldFish);
    }
}
