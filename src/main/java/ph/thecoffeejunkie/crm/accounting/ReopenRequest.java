package ph.thecoffeejunkie.crm.accounting;

/** The reason is checked in the service, after the ADMIN check, so a non-admin gets 403 rather than 400. */
record ReopenRequest(String reason) {
}
