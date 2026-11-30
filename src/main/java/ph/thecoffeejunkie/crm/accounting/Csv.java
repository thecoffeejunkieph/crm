package ph.thecoffeejunkie.crm.accounting;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

/** CRLF-separated CSV; a cell holding a comma, quote or line break is quoted. Null cells are empty. */
final class Csv {

    private Csv() {
    }

    static String write(List<String> header, List<List<?>> rows) {
        StringBuilder b = new StringBuilder(line(header));
        rows.forEach(r -> b.append(line(r)));
        return b.toString();
    }

    private static String line(List<?> cells) {
        return cells.stream().map(Csv::cell).collect(Collectors.joining(",")) + "\r\n";
    }

    static String cell(Object v) {
        String s = v == null ? "" : v instanceof BigDecimal d ? d.toPlainString() : v.toString();
        return s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")
                ? "\"" + s.replace("\"", "\"\"") + "\"" : s;
    }
}
