package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.policy.ChangePaymentDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.GiveMandateDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SavePolicyDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SaveStockRuleDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.VacationDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.policy.PolicyDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongPasswordException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.InvalidCardException;
import bg.sofia.uni.fmi.smartfridge.exception.policy.PolicyNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.GroupingMode;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PolicyService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.MERCHANT_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.PASSWORD;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.policy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {PolicyController.class})
public class PolicyControllerTests extends BaseControllerTests {
    private static final SavePolicyDTO SAVE_POLICY_DTO = new SavePolicyDTO(AutonomyLevel.SEMI_AUTO,
            new BigDecimal("30"), new BigDecimal("80"), new BigDecimal("100"), new BigDecimal("400"), 15,
            GroupingMode.IMMEDIATE, 1, null, 120, false, Set.of(MERCHANT_ID), Set.of(), Set.of(), PASSWORD);
    private static final ChangePaymentDTO CHANGE_PAYMENT_DTO = new ChangePaymentDTO(PaymentType.CARD, "card-1", PASSWORD);
    private static final SaveStockRuleDTO SAVE_RULE_DTO = new SaveStockRuleDTO(BigDecimal.ONE, RefillMode.UP_TO,
            new BigDecimal("3"), null, Set.of());

    @MockitoBean
    private PolicyService policyService;

    @MockitoBean
    private OrderFlowService orderFlowService;

    @Test
    public void testGetPolicy_ReturnsOk() throws Exception {
        when(policyService.get(HOUSEHOLD_ID)).thenReturn(PolicyDetailsDTO.from(policy(), List.of()));

        mockMvc.perform(asMember(get("/api/policy")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.autonomyLevel").value(AutonomyLevel.AUTONOMOUS.name()))
                .andExpect(jsonPath("$.paymentType").value(PaymentType.WALLET.name()))
                .andExpect(jsonPath("$.reviewWindowMinutes").value(120));
    }

    @Test
    public void testGetPolicy_ReturnsNotFoundWhenMissing() throws Exception {
        when(policyService.get(HOUSEHOLD_ID))
                .thenThrow(new PolicyNotFoundException(ExceptionMessages.Policy.policyNotFound()));

        mockMvc.perform(asOwner(get("/api/policy")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Policy.policyNotFound()));
    }

    @Test
    public void testGetPolicy_ReturnsUnauthorizedWithoutToken() throws Exception {
        unauthorizedRequest(get("/api/policy"));
    }

    @Test
    public void testSavePolicy_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(put("/api/policy"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(SAVE_POLICY_DTO)))
                .andExpect(status().isNoContent());

        verify(policyService).save(OWNER, SAVE_POLICY_DTO);
    }

    @Test
    public void testSavePolicy_ReturnsBadRequestOnInvalidData() throws Exception {
        SavePolicyDTO invalid = new SavePolicyDTO(null, new BigDecimal("-1"), new BigDecimal("80"),
                new BigDecimal("100"), new BigDecimal("400"), 15, GroupingMode.IMMEDIATE, 0, null, 120, false,
                Set.of(), Set.of(), Set.of(), "");

        mockMvc.perform(asOwner(put("/api/policy"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.autonomyLevel").exists())
                .andExpect(jsonPath("$.fields.semiAutoLimit").value(ValidationConstants.MONEY_RANGE))
                .andExpect(jsonPath("$.fields.groupMinItems").exists())
                .andExpect(jsonPath("$.fields.password").value(ValidationConstants.CONFIRM_PASSWORD));
        verify(policyService, never()).save(any(), any());
    }

    @Test
    public void testSavePolicy_ReturnsForbiddenWhenNotOwner() throws Exception {
        doThrow(new NotHouseholdOwnerException(ExceptionMessages.Auth.ownerOnly()))
                .when(policyService).save(eq(MEMBER), any());

        mockMvc.perform(asMember(put("/api/policy"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(SAVE_POLICY_DTO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Auth.ownerOnly()));
    }

    @Test
    public void testSavePolicy_ReturnsForbiddenOnWrongPassword() throws Exception {
        doThrow(new WrongPasswordException(ExceptionMessages.Auth.wrongPassword()))
                .when(policyService).save(eq(OWNER), any());

        mockMvc.perform(asOwner(put("/api/policy"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(SAVE_POLICY_DTO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Auth.wrongPassword()));
    }

    @Test
    public void testChangePayment_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(put("/api/policy/payment"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(CHANGE_PAYMENT_DTO)))
                .andExpect(status().isNoContent());

        verify(policyService).changePayment(OWNER, CHANGE_PAYMENT_DTO);
    }

    @Test
    public void testChangePayment_ReturnsBadRequestWhenMethodIsMissing() throws Exception {
        mockMvc.perform(asOwner(put("/api/policy/payment"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new ChangePaymentDTO(null, null, PASSWORD))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.type").value(ValidationConstants.Payment.NULL_METHOD));
    }

    @Test
    public void testChangePayment_ReturnsBadRequestOnUnknownCard() throws Exception {
        doThrow(new InvalidCardException(ExceptionMessages.Payment.unknownCard()))
                .when(policyService).changePayment(any(), any());

        mockMvc.perform(asOwner(put("/api/policy/payment"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(CHANGE_PAYMENT_DTO)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Payment.unknownCard()));
    }

    @Test
    public void testGiveMandate_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(post("/api/policy/mandate"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new GiveMandateDTO(PASSWORD))))
                .andExpect(status().isNoContent());

        verify(policyService).giveMandate(OWNER, PASSWORD);
    }

    @Test
    public void testGiveMandate_ReturnsBadRequestOnBlankPassword() throws Exception {
        mockMvc.perform(asOwner(post("/api/policy/mandate"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new GiveMandateDTO(""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.password").value(ValidationConstants.CONFIRM_PASSWORD))
                .andExpect(jsonPath("$.message").value(ValidationConstants.CONFIRM_PASSWORD));
    }

    @Test
    public void testStopPayments_ReturnsNoContent() throws Exception {
        mockMvc.perform(asOwner(post("/api/policy/stop")))
                .andExpect(status().isNoContent());

        verify(policyService).stopPayments(OWNER);
    }

    @Test
    public void testSetVacation_ReturnsNewOrderIds() throws Exception {
        when(orderFlowService.checkStock(HOUSEHOLD_ID)).thenReturn(List.of());

        mockMvc.perform(asOwner(put("/api/policy/vacation"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new VacationDTO(TODAY.plusDays(10)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newOrderIds").isEmpty());

        verify(policyService).setVacation(OWNER, TODAY.plusDays(10));
    }

    @Test
    public void testSetVacation_EndsVacationWhenDateIsMissing() throws Exception {
        when(orderFlowService.checkStock(HOUSEHOLD_ID)).thenReturn(List.of(ORDER_ID));

        mockMvc.perform(asOwner(put("/api/policy/vacation"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new VacationDTO(null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newOrderIds[0]").value(ORDER_ID.toString()));

        verify(policyService).setVacation(OWNER, null);
    }

    @Test
    public void testSetVacation_ReturnsBadRequestOnDateInThePast() throws Exception {
        doThrow(new InvalidRequestException(ExceptionMessages.dateInThePast()))
                .when(policyService).setVacation(any(), any());

        mockMvc.perform(asOwner(put("/api/policy/vacation"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(new VacationDTO(TODAY.minusDays(1)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.dateInThePast()));
        verify(orderFlowService, never()).checkStock(any());
    }

    @Test
    public void testSaveRule_ReturnsNewOrderIds() throws Exception {
        when(orderFlowService.checkStock(HOUSEHOLD_ID)).thenReturn(List.of(ORDER_ID));

        mockMvc.perform(asOwner(put("/api/rules/%s".formatted(MILK_ID)))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(SAVE_RULE_DTO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.newOrderIds[0]").value(ORDER_ID.toString()));

        verify(policyService).saveRule(OWNER, MILK_ID, SAVE_RULE_DTO);
    }

    @Test
    public void testSaveRule_ReturnsBadRequestOnInvalidData() throws Exception {
        SaveStockRuleDTO invalid = new SaveStockRuleDTO(null, RefillMode.UP_TO, null, BigDecimal.ZERO, Set.of());

        mockMvc.perform(asOwner(put("/api/rules/%s".formatted(MILK_ID)))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.minQuantity").value(ValidationConstants.StockRule.NULL_MIN_QUANTITY))
                .andExpect(jsonPath("$.fields.refillAmount").value(ValidationConstants.StockRule.NULL_REFILL_AMOUNT))
                .andExpect(jsonPath("$.fields.maxUnitPrice").value(ValidationConstants.MONEY_RANGE));
    }

    @Test
    public void testSaveRule_ReturnsBadRequestWhenTargetIsNotAboveMinimum() throws Exception {
        doThrow(new InvalidRequestException(ExceptionMessages.Policy.targetNotAboveMinimum()))
                .when(policyService).saveRule(any(), any(), any());

        mockMvc.perform(asOwner(put("/api/rules/%s".formatted(MILK_ID)))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(SAVE_RULE_DTO)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Policy.targetNotAboveMinimum()));
    }

    @Test
    public void testSaveRule_ReturnsNotFoundWhenProductIsMissing() throws Exception {
        doThrow(new ProductNotFoundException(ExceptionMessages.Product.productNotFound()))
                .when(policyService).saveRule(any(), any(), any());

        mockMvc.perform(asOwner(put("/api/rules/%s".formatted(MILK_ID)))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(SAVE_RULE_DTO)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Product.productNotFound()));
    }
}
