package ph.thecoffeejunkie.crm.accounting;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import ph.thecoffeejunkie.crm.IntegrationTest;
import ph.thecoffeejunkie.crm.shared.Role;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static ph.thecoffeejunkie.crm.CsrfSupport.csrf;

@IntegrationTest
class ExpenseApprovalIT {

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;

    AccountingFixture f;
    long adminId, repId, account, opex;
    RequestPostProcessor admin, accountant, rep;

    @BeforeEach
    void seed() {
        f = new AccountingFixture(jdbc, mvc);
        adminId = f.user("adm", Role.ADMIN);
        admin = AccountingFixture.as(adminId, Role.ADMIN);
        accountant = AccountingFixture.as(f.user("acc", Role.ACCOUNTANT), Role.ACCOUNTANT);
        repId = f.user("rep", Role.SALES);
        rep = AccountingFixture.as(repId, Role.SALES);
        account = f.account("Main", "0", LocalDate.of(2001, 1, 1));
        opex = f.category("Rent", CategorySection.OPERATING);
    }

    @AfterEach
    void cleanUp() {
        f.cleanUp();
    }

    /** A staff expense, so it starts PENDING. */
    private long pending(String date) throws Exception {
        String body = "{\"spentOn\":\"" + date + "\",\"categoryId\":" + opex + ",\"description\":\"x\",\"accountId\":"
                + account + ",\"method\":\"CASH\",\"vatTreatment\":\"VATABLE\",\"grossAmount\":1120.00,\"ewtPct\":2}";
        String json = mvc.perform(post("/api/accounting/expenses").contentType("application/json").content(body)
                        .with(csrf(mvc)).with(rep)).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private long version(long id) {
        return jdbc.queryForObject("select version from expense where id = ?", Long.class, id);
    }

    private ResultActions act(long id, String verb, String body, RequestPostProcessor who) throws Exception {
        return mvc.perform(post("/api/accounting/expenses/" + id + "/" + verb).contentType("application/json")
                .content(body).with(csrf(mvc)).with(who));
    }

    private String statusOf(long id) {
        return jdbc.queryForObject("select status from expense where id = ?", String.class, id);
    }

    private List<Map<String, Object>> movements(long id) {
        return jdbc.queryForList("select direction, amount, occurred_on, reverses_id from cash_movement "
                + "where source_type = 'EXPENSE' and source_id = ? order by id", id);
    }

    @Test
    void approvePostsAndRecordsApprover() throws Exception {
        long id = pending("2001-03-10");
        act(id, "approve", "{\"version\":" + version(id) + "}", admin).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        assertThat(movements(id)).hasSize(1);
        assertThat(movements(id).getFirst().get("direction")).isEqualTo("OUT");
        assertThat(movements(id).getFirst().get("amount")).hasToString("1100.00");
        assertThat(jdbc.queryForObject("select approved_by from expense where id = ?", Long.class, id))
                .isEqualTo(adminId);
        assertThat(jdbc.queryForObject("select approved_at is not null from expense where id = ?", Boolean.class, id))
                .isTrue();
    }

    @Test
    void rejectNotifiesRecorderAndPostsNothing() throws Exception {
        long id = pending("2001-03-10");
        act(id, "reject", "{\"version\":" + version(id) + ",\"reason\":\"No receipt\"}", admin)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectReason").value("No receipt"));
        assertThat(movements(id)).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from notification where type = 'EXPENSE_REJECTED' "
                + "and entity_type = 'EXPENSE' and entity_id = ? and recipient_user_id = ?", Integer.class, id, repId))
                .isEqualTo(1);
    }

    @Test
    void accountantCannotApproveOrReject() throws Exception {
        long id = pending("2001-03-10");
        act(id, "approve", "{}", accountant).andExpect(status().isForbidden());
        act(id, "reject", "{}", accountant).andExpect(status().isForbidden());
        act(id, "approve", "{}", rep).andExpect(status().isForbidden());
        assertThat(statusOf(id)).isEqualTo("PENDING");
    }

    @Test
    void closeRefusedWhilePending() throws Exception {
        pending("2001-05-10");
        mvc.perform(post("/api/accounting/periods/2001-05/close").with(csrf(mvc)).with(admin))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"))
                .andExpect(jsonPath("$.detail").value("1 expenses dated in May 2001 are waiting for approval."));
    }

    @Test
    void approvalRefusedInClosedMonth() throws Exception {
        long id = pending("2001-06-10");
        mvc.perform(post("/api/accounting/periods/2001-05/close").with(csrf(mvc)).with(admin))
                .andExpect(status().isOk());
        jdbc.update("update expense set spent_on = '2001-05-10' where id = ?", id);
        act(id, "approve", "{\"version\":" + version(id) + "}", admin).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("spentOn"));
        assertThat(statusOf(id)).isEqualTo("PENDING");
        assertThat(movements(id)).isEmpty();
    }

    @Test
    void voidReversesDatedToday() throws Exception {
        long id = pending("2001-03-10");
        act(id, "approve", "{\"version\":" + version(id) + "}", admin).andExpect(status().isOk());
        act(id, "void", "{\"reason\":\"duplicate\"}", accountant).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("VOID")).andExpect(jsonPath("$.voidReason").value("duplicate"));
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Manila"));
        var m = movements(id);
        assertThat(m).hasSize(2);
        assertThat(m.get(1).get("direction")).isEqualTo("IN");
        assertThat(m.get(1).get("occurred_on")).hasToString(today.toString());
        assertThat(jdbc.queryForObject("select voided_on from expense where id = ?", LocalDate.class, id))
                .isEqualTo(today);
        act(id, "void", "{\"reason\":\"again\"}", admin).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));
        act(id, "void", "{\"reason\":\"x\"}", rep).andExpect(status().isForbidden());
    }

    @Test
    void staleVersionRefused() throws Exception {
        long id = pending("2001-03-10");
        act(id, "approve", "{\"version\":" + (version(id) + 5) + "}", admin).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("STALE_VERSION"));
        assertThat(statusOf(id)).isEqualTo("PENDING");
    }
}
