package com.fifthtide.model;

/** Encapsulation: there is no public writable balance. */
public final class Wallet {
    private int balance;

    Wallet(int balance) { restore(balance); }
    public int balance() { return balance; }

    boolean spend(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative price");
        if (balance < amount) return false;
        balance -= amount;
        return true;
    }

    void credit(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative credit");
        balance = Math.addExact(balance, amount);
    }

    void restore(int amount) {
        if (amount < 0) throw new IllegalArgumentException("Negative balance");
        balance = amount;
    }
}
