package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.household.UpdateHouseholdDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.UserDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.household.HouseholdDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.AuditEntryDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.NotificationDTO;
import bg.sofia.uni.fmi.smartfridge.exception.auth.AccountNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongPasswordException;
import bg.sofia.uni.fmi.smartfridge.exception.journal.NotificationNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.service.contract.AccountService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReportService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.PASSWORD;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {HouseholdController.class})
public class HouseholdControllerTests extends BaseControllerTests {
    private static final UpdateHouseholdDTO UPDATE_DTO = new UpdateHouseholdDTO("New home", "2 Main Street", PASSWORD);

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private ReportService reportService;

    @Test
    public void testMe_ReturnsOk() throws Exception {
        when(accountService.me(MEMBER)).thenReturn(
                new UserDetailsDTO(MEMBER.id(), MEMBER.name(), "member@mail.com", Role.MEMBER, "Home", "1 Main Street"));

        mockMvc.perform(asMember(get("/api/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(MEMBER.id().toString()))
                .andExpect(jsonPath("$.role").value(Role.MEMBER.name()))
                .andExpect(jsonPath("$.householdName").value("Home"));
    }

    @Test
    public void testMe_ReturnsUnauthorizedWithoutToken() throws Exception {
        unauthorizedRequest(get("/api/me"));
    }

    @Test
    public void testMe_ReturnsUnauthorizedWhenAccountIsMissing() throws Exception {
        when(accountService.me(OWNER))
                .thenThrow(new AccountNotFoundException(ExceptionMessages.Auth.accountNotFound()));

        mockMvc.perform(asOwner(get("/api/me")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Auth.accountNotFound()));
    }

    @Test
    public void testGetHousehold_ReturnsOk() throws Exception {
        when(accountService.household(OWNER))
                .thenReturn(new HouseholdDetailsDTO("Home", "1 Main Street", "ABCD2345", List.of()));

        mockMvc.perform(asOwner(get("/api/household")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Home"))
                .andExpect(jsonPath("$.inviteCode").value("ABCD2345"));
    }

    @Test
    public void testUpdateHousehold_ReturnsNoContentWhenSuccessful() throws Exception {
        mockMvc.perform(asOwner(put("/api/household"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(UPDATE_DTO)))
                .andExpect(status().isNoContent());

        verify(accountService).updateHousehold(OWNER, UPDATE_DTO);
    }

    @Test
    public void testUpdateHousehold_ReturnsBadRequestOnInvalidData() throws Exception {
        UpdateHouseholdDTO invalid = new UpdateHouseholdDTO("", " ", null);

        mockMvc.perform(asOwner(put("/api/household"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").value(ValidationConstants.Household.BLANK_NAME))
                .andExpect(jsonPath("$.fields.address").value(ValidationConstants.Household.BLANK_ADDRESS))
                .andExpect(jsonPath("$.fields.password").value(ValidationConstants.CONFIRM_PASSWORD));
        verify(accountService, never()).updateHousehold(any(), any());
    }

    @Test
    public void testUpdateHousehold_ReturnsForbiddenWhenNotOwner() throws Exception {
        doThrow(new NotHouseholdOwnerException(ExceptionMessages.Auth.ownerOnly()))
                .when(accountService).updateHousehold(eq(MEMBER), any());

        mockMvc.perform(asMember(put("/api/household"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(UPDATE_DTO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Auth.ownerOnly()));
    }

    @Test
    public void testUpdateHousehold_ReturnsForbiddenOnWrongPassword() throws Exception {
        doThrow(new WrongPasswordException(ExceptionMessages.Auth.wrongPassword()))
                .when(accountService).updateHousehold(eq(OWNER), any());

        mockMvc.perform(asOwner(put("/api/household"))
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(UPDATE_DTO)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Auth.wrongPassword()));
    }

    @Test
    public void testGetNotifications_ReturnsOk() throws Exception {
        NotificationDTO notification = new NotificationDTO(uuid(1), NotificationType.APPROVAL, "Waiting", "Approve it.",
                ORDER_ID, NOW, false);
        when(reportService.notifications(HOUSEHOLD_ID)).thenReturn(List.of(notification));

        mockMvc.perform(asMember(get("/api/notifications")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value(NotificationType.APPROVAL.name()))
                .andExpect(jsonPath("$[0].orderId").value(ORDER_ID.toString()))
                .andExpect(jsonPath("$[0].read").value(false));
    }

    @Test
    public void testMarkNotificationsRead_ReturnsNoContent() throws Exception {
        mockMvc.perform(asMember(post("/api/notifications/read")))
                .andExpect(status().isNoContent());

        verify(reportService).markAllRead(HOUSEHOLD_ID);
    }

    @Test
    public void testMarkNotificationRead_ReturnsNoContent() throws Exception {
        mockMvc.perform(asMember(post("/api/notifications/" + uuid(7) + "/read")))
                .andExpect(status().isNoContent());

        verify(reportService).markRead(HOUSEHOLD_ID, uuid(7));
    }

    @Test
    public void testDismissNotification_ReturnsNoContent() throws Exception {
        mockMvc.perform(asMember(delete("/api/notifications/" + uuid(7))))
                .andExpect(status().isNoContent());

        verify(reportService).dismiss(HOUSEHOLD_ID, uuid(7));
    }

    @Test
    public void testDismissNotification_ReturnsNotFoundWhenMissing() throws Exception {
        doThrow(new NotificationNotFoundException(ExceptionMessages.Notification.notificationNotFound()))
                .when(reportService).dismiss(HOUSEHOLD_ID, uuid(7));

        mockMvc.perform(asMember(delete("/api/notifications/" + uuid(7))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Notification.notificationNotFound()));
    }

    @Test
    public void testGetAudit_ReturnsOk() throws Exception {
        AuditEntryDTO entry = new AuditEntryDTO(uuid(1), "Owner", "Order created", "Milk from Shop.", ORDER_ID, NOW);
        when(reportService.audit(HOUSEHOLD_ID)).thenReturn(List.of(entry));

        mockMvc.perform(asOwner(get("/api/audit")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].actor").value("Owner"))
                .andExpect(jsonPath("$[0].action").value("Order created"));
    }
}
