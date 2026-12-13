package in.edutenant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import java.math.BigDecimal;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** Raising a bill, taking a payment and the arithmetic in between. */
class FeeFlowTest extends ApiTestBase {

    private JsonNode getJson(String path, String token) throws Exception {
        return json.readTree(mvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode postJson(String path, String token, String body, int expectedStatus) throws Exception {
        String out = mvc.perform(post(path).header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
        return out.isBlank() ? null : json.readTree(out);
    }

    private long aaravId() throws Exception {
        for (JsonNode s : getJson("/api/students", sunriseAdmin)) {
            if ("Aarav Patel".equals(s.get("fullName").asText())) {
                return s.get("id").asLong();
            }
        }
        throw new IllegalStateException("demo child missing");
    }

    @Test
    @DisplayName("A bill adds its lines up, and a payment reduces what is left")
    void billAndPayment() throws Exception {
        long studentId = aaravId();
        JsonNode invoice = postJson("/api/invoices", sunriseAdmin, """
                {"studentId":%d,"title":"Term 2 fees","items":[
                  {"description":"Tuition","amount":4000},
                  {"description":"Transport","amount":1500}]}""".formatted(studentId), 200);

        Assertions.assertEquals(new BigDecimal("5500.00"), invoice.get("total").decimalValue().setScale(2));
        Assertions.assertEquals("UNPAID", invoice.get("status").asText());
        Assertions.assertEquals(2, invoice.get("items").size());
        long invoiceId = invoice.get("id").asLong();

        JsonNode receipt = postJson("/api/invoices/" + invoiceId + "/payments", sunriseAdmin,
                """
                        {"amount":2000,"mode":"UPI","reference":"UPI-123"}""", 200);
        Assertions.assertEquals(new BigDecimal("3500.00"), receipt.get("invoiceBalance").decimalValue().setScale(2));
        Assertions.assertTrue(receipt.get("receiptNo").asText().startsWith("RCP-"));

        JsonNode after = getJson("/api/invoices/" + invoiceId, sunriseAdmin);
        Assertions.assertEquals("PARTIAL", after.get("status").asText());

        postJson("/api/invoices/" + invoiceId + "/payments", sunriseAdmin,
                """
                        {"amount":3500,"mode":"CASH"}""", 200);
        JsonNode settled = getJson("/api/invoices/" + invoiceId, sunriseAdmin);
        Assertions.assertEquals("PAID", settled.get("status").asText());
        Assertions.assertEquals(0, settled.get("balance").decimalValue().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("A payment larger than the balance is refused")
    void overpaymentRefused() throws Exception {
        JsonNode invoice = postJson("/api/invoices", sunriseAdmin, """
                {"studentId":%d,"title":"Library fee","items":[{"description":"Library","amount":500}]}"""
                .formatted(aaravId()), 200);

        mvc.perform(post("/api/invoices/" + invoice.get("id").asLong() + "/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":5000,\"mode\":\"CASH\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A bill with no lines is refused")
    void emptyBillRefused() throws Exception {
        mvc.perform(post("/api/invoices").header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"studentId\":%d,\"title\":\"Nothing\"}".formatted(aaravId())))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A bill built from the school's fee heads picks up their names and amounts")
    void billFromFeeHeads() throws Exception {
        JsonNode heads = getJson("/api/fee-heads", sunriseAdmin);
        Assertions.assertTrue(heads.size() > 0, "the demo data sets up fee heads");
        long headId = heads.get(0).get("id").asLong();
        BigDecimal headAmount = heads.get(0).get("amount").decimalValue();

        JsonNode invoice = postJson("/api/invoices", sunriseAdmin,
                """
                        {"studentId":%d,"feeHeadIds":[%d]}""".formatted(aaravId(), headId), 200);
        Assertions.assertEquals(0, invoice.get("total").decimalValue().compareTo(headAmount));
        Assertions.assertEquals(heads.get(0).get("name").asText(),
                invoice.get("items").get(0).get("description").asText());
    }

    @Test
    @DisplayName("A cancelled bill takes no payment")
    void cancelledBillTakesNoPayment() throws Exception {
        JsonNode invoice = postJson("/api/invoices", sunriseAdmin, """
                {"studentId":%d,"title":"To cancel","items":[{"description":"Fee","amount":100}]}"""
                .formatted(aaravId()), 200);
        long invoiceId = invoice.get("id").asLong();

        mvc.perform(post("/api/invoices/" + invoiceId + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mvc.perform(post("/api/invoices/" + invoiceId + "/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(sunriseAdmin))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"amount\":100,\"mode\":\"CASH\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("A parent can read their own child's receipt")
    void parentCanReadOwnReceipt() throws Exception {
        JsonNode invoices = getJson("/api/invoices", aaravParent);
        Assertions.assertTrue(invoices.size() > 0);
        JsonNode withPayment = null;
        for (JsonNode i : invoices) {
            if (i.get("payments").size() > 0) {
                withPayment = i;
                break;
            }
        }
        Assertions.assertNotNull(withPayment, "the demo data records a part payment");
        long paymentId = withPayment.get("payments").get(0).get("id").asLong();

        mvc.perform(get("/api/payments/" + paymentId + "/receipt")
                        .header(HttpHeaders.AUTHORIZATION, bearer(aaravParent)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentName").value("Aarav Patel"));
    }

    @Test
    @DisplayName("A parent cannot read another family's receipt")
    void parentCannotReadAnotherFamilysReceipt() throws Exception {
        JsonNode allInvoices = getJson("/api/invoices", sunriseAdmin);
        long foreignPaymentId = -1;
        for (JsonNode i : allInvoices) {
            if (i.get("payments").size() > 0 && !"Aarav Patel".equals(i.path("studentName").asText())) {
                foreignPaymentId = i.get("payments").get(0).get("id").asLong();
                break;
            }
        }
        if (foreignPaymentId < 0) {
            // Create one against the other family so there is something to try for.
            long diyaId = getJson("/api/students", diyaParent).get(0).get("id").asLong();
            JsonNode invoice = postJson("/api/invoices", sunriseAdmin, """
                    {"studentId":%d,"title":"Other family","items":[{"description":"Fee","amount":300}]}"""
                    .formatted(diyaId), 200);
            JsonNode receipt = postJson("/api/invoices/" + invoice.get("id").asLong() + "/payments",
                    sunriseAdmin, "{\"amount\":300,\"mode\":\"CASH\"}", 200);
            foreignPaymentId = getJson("/api/invoices/" + invoice.get("id").asLong(), sunriseAdmin)
                    .get("payments").get(0).get("id").asLong();
            Assertions.assertNotNull(receipt);
        }

        mvc.perform(get("/api/payments/" + foreignPaymentId + "/receipt")
                        .header(HttpHeaders.AUTHORIZATION, bearer(aaravParent)))
                .andExpect(status().is4xxClientError());
    }
}
