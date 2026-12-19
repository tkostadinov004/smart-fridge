package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.payment.TopUpDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.MoneyOverviewDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.WalletDTO;
import bg.sofia.uni.fmi.smartfridge.exception.payment.WalletNotFoundException;
import bg.sofia.uni.fmi.smartfridge.service.contract.PaymentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReportService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;

import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {MoneyController.class})
public class MoneyControllerTests extends BaseControllerTests {
    private static final String REQUEST_ID = "top-up-1";
    private static final BigDecimal AMOUNT = new BigDecimal("20");

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private ReportService reportService;

    private void expectInvalidAmount(BigDecimal amount, String message) throws Exception {
        mockMvc.perform(asOwner(post("/api/money/top-up"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new TopUpDTO(amount, REQUEST_ID))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.amount").value(message));
        verify(paymentService, never()).topUp(any(), any(), any());
    }

    @Test
    public void testGetMoney_ReturnsOk() throws Exception {
        MoneyOverviewDTO overview = new MoneyOverviewDTO(new WalletDTO(new BigDecimal("50"), BigDecimal.TEN,
                new BigDecimal("40")), BigDecimal.ZERO, new BigDecimal("100"), BigDecimal.ZERO, new BigDecimal("400"),
                List.of(), List.of(), List.of());
        when(reportService.money(HOUSEHOLD_ID)).thenReturn(overview);

        mockMvc.perform(asOwner(get("/api/money")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wallet.available").value(40))
                .andExpect(jsonPath("$.monthlyBudget").value(400));
    }

    @Test
    public void testGetMoney_ReturnsUnauthorizedWithoutToken() throws Exception {
        unauthorizedRequest(get("/api/money"));
    }

    @Test
    public void testTopUp_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(post("/api/money/top-up"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new TopUpDTO(AMOUNT, REQUEST_ID))))
                .andExpect(status().isNoContent());

        verify(paymentService).topUp(OWNER, AMOUNT, REQUEST_ID);
    }

    @Test
    public void testTopUp_ReturnsBadRequestWhenAmountIsMissing() throws Exception {
        expectInvalidAmount(null, ValidationConstants.Payment.NULL_AMOUNT);
    }

    @Test
    public void testTopUp_ReturnsBadRequestWhenAmountIsTooSmall() throws Exception {
        expectInvalidAmount(new BigDecimal("0.5"), ValidationConstants.Payment.MIN_TOP_UP);
    }

    @Test
    public void testTopUp_ReturnsBadRequestWhenAmountIsTooLarge() throws Exception {
        expectInvalidAmount(new BigDecimal("1001"), ValidationConstants.Payment.MAX_TOP_UP);
    }

    @Test
    public void testTopUp_ReturnsBadRequestWhenAmountHasTooManyDecimals() throws Exception {
        expectInvalidAmount(new BigDecimal("10.005"), ValidationConstants.Payment.TOP_UP_DIGITS);
    }

    @Test
    public void testTopUp_ReturnsBadRequestWhenRequestIdIsMissing() throws Exception {
        mockMvc.perform(asOwner(post("/api/money/top-up"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new TopUpDTO(AMOUNT, ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.requestId").exists());
    }

    @Test
    public void testTopUp_ReturnsNotFoundWhenWalletIsMissing() throws Exception {
        doThrow(new WalletNotFoundException(ExceptionMessages.Payment.walletNotFound()))
                .when(paymentService).topUp(any(), any(), any());

        mockMvc.perform(asOwner(post("/api/money/top-up"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new TopUpDTO(AMOUNT, REQUEST_ID))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Payment.walletNotFound()));
    }
}
