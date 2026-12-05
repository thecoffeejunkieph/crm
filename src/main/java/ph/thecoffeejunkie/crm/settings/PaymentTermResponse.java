package ph.thecoffeejunkie.crm.settings;

public record PaymentTermResponse(long id, String name, int days, boolean archived, long version) {
}
