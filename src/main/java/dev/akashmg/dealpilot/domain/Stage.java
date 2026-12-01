package dev.akashmg.dealpilot.domain;

/** Pipeline stages in order. Deals only move forward, except to CLOSED_LOST. */
public enum Stage {
    LEAD, QUALIFIED, DEMO, PROPOSAL, NEGOTIATION, CLOSED_WON, CLOSED_LOST;

    public boolean isClosed() {
        return this == CLOSED_WON || this == CLOSED_LOST;
    }
}
