package ph.thecoffeejunkie.crm.accounting;

public enum Direction {
    IN, OUT;

    Direction opposite() {
        return this == IN ? OUT : IN;
    }
}
