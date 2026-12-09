package ph.thecoffeejunkie.crm.accounting;

enum OwnerEntryKind {
    CAPITAL_IN("Capital in", Direction.IN, Activity.FINANCING, CashLine.OWNER_CAPITAL),
    DRAWING("Owner drawing", Direction.OUT, Activity.FINANCING, CashLine.OWNER_DRAWINGS),
    LOAN_IN("Loan received", Direction.IN, Activity.FINANCING, CashLine.LOANS_IN),
    LOAN_REPAYMENT("Loan repayment", Direction.OUT, Activity.FINANCING, CashLine.LOAN_REPAYMENTS),
    OTHER_INCOME("Other income", Direction.IN, Activity.OPERATING, CashLine.OTHER_INCOME);

    final String label;
    final Direction direction;
    final Activity activity;
    final CashLine line;

    OwnerEntryKind(String label, Direction direction, Activity activity, CashLine line) {
        this.label = label;
        this.direction = direction;
        this.activity = activity;
        this.line = line;
    }
}
