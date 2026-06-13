package com.factory.api;

/**
 * Represents the current state of a production slot.
 *
 * IDLE        - slot is empty, shows the product icon, player can start production
 * IN_PROGRESS - production is running, shows the timer icon
 * READY       - production is done, shows the ready icon, player can collect
 * LOCKED      - slot is locked, no interaction allowed
 */
public enum SlotState {
    IDLE,
    IN_PROGRESS,
    READY,
    LOCKED
}
