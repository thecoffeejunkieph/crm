package ph.thecoffeejunkie.crm.insights;

import org.junit.jupiter.api.Test;
import ph.thecoffeejunkie.crm.shared.DomainException;
import ph.thecoffeejunkie.crm.shared.ErrorCode;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PeriodTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-12-04T04:00:00Z"), ZoneId.of("Asia/Manila"));

    @Test
    void dayIsOneManilaDay() {
        Period p = Period.parse("day", "2026-12-03", clock);
        assertThat(p).isEqualTo(new Period("day", LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 4)));
    }

    @Test
    void dayPreviousIsYesterday() {
        Period p = Period.parse("day", "2026-12-03", clock).previous();
        assertThat(p).isEqualTo(new Period("day", LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 3)));
    }

    @Test
    void dayOutsideWindowIsRejected() {
        for (String d : new String[] {"2024-11-04", "2026-12-05"}) {
            assertThatThrownBy(() -> Period.parse("day", d, clock)).isInstanceOfSatisfying(DomainException.class,
                    e -> assertThat(e.code()).isEqualTo(ErrorCode.INSIGHTS_BAD_MONTH));
        }
    }
}
