package ph.thecoffeejunkie.crm.customers;

/** What a merge moves. Contacts, addresses and files count only the active ones; archived ones move along. */
record CustomerMergeCounts(long orders, long contacts, long addresses, long deals, long followUps, long leads,
                           long files) {
}
