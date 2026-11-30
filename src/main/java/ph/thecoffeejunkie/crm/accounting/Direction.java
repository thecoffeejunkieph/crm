package ph.thecoffeejunkie.crm.accounting;

enum Direction {
    IN, OUT;

    Direction opposite() {
        return this == IN ? OUT : IN;
    }
}
