package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserLoginDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserRegisterDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.household.UpdateHouseholdDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.UserDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.household.HouseholdDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.AccountNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongCredentialsException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongPasswordException;
import bg.sofia.uni.fmi.smartfridge.exception.household.InvalidInviteCodeException;
import bg.sofia.uni.fmi.smartfridge.exception.user.UserAlreadyExistsException;
import bg.sofia.uni.fmi.smartfridge.model.AppUser;
import bg.sofia.uni.fmi.smartfridge.model.Household;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.payment.Wallet;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.repository.AppUserRepository;
import bg.sofia.uni.fmi.smartfridge.repository.HouseholdRepository;
import bg.sofia.uni.fmi.smartfridge.repository.MerchantRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.WalletRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.PasswordCheck;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.SampleDataService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.PASSWORD;
import static bg.sofia.uni.fmi.smartfridge.TestData.appUser;
import static bg.sofia.uni.fmi.smartfridge.TestData.household;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class AccountServiceImplTests {
    private static final UserRegisterDTO NEW_HOUSEHOLD =
            new UserRegisterDTO(" Owner ", " Owner@Mail.bg ", PASSWORD, " Home ", " 1 Main Street ", null, false);
    private static final UserRegisterDTO JOIN_HOUSEHOLD =
            new UserRegisterDTO("Member", "member@mail.bg", PASSWORD, null, null, " abcd2345 ", true);
    private static final UserLoginDTO LOGIN = new UserLoginDTO(" Owner@Mail.bg ", PASSWORD);

    @Mock
    private AppUserRepository users;
    @Mock
    private HouseholdRepository households;
    @Mock
    private PolicyRepository policies;
    @Mock
    private WalletRepository wallets;
    @Mock
    private MerchantRepository merchants;
    @Mock
    private SampleDataService sampleData;
    @Mock
    private PasswordEncoder encoder;
    @Mock
    private PasswordCheck passwords;
    @Mock
    private JournalService journal;

    private AccountServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new AccountServiceImpl(users, households, policies, wallets, merchants, sampleData, encoder,
                passwords, journal, CLOCK);
    }

    @Test
    void testRegister_ThrowsWhenEmailIsTaken() {
        when(users.existsByEmail("owner@mail.bg")).thenReturn(true);

        assertThatThrownBy(() -> service.register(NEW_HOUSEHOLD))
                .hasMessage(ExceptionMessages.User.userAlreadyExists())
                .isExactlyInstanceOf(UserAlreadyExistsException.class);

        verify(users, never()).save(any());
    }

    @Test
    void testRegister_ThrowsOnInvalidInviteCode() {
        when(users.existsByEmail(JOIN_HOUSEHOLD.email())).thenReturn(false);
        when(households.findByInviteCode("ABCD2345")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.register(JOIN_HOUSEHOLD))
                .hasMessage(ExceptionMessages.Household.invalidInviteCode())
                .isExactlyInstanceOf(InvalidInviteCodeException.class);
    }

    @Test
    void testRegister_ThrowsWhenNewHouseholdHasNoAddress() {
        UserRegisterDTO dto = new UserRegisterDTO("Owner", "owner@mail.bg", PASSWORD, "Home", " ", null, false);
        when(users.existsByEmail(dto.email())).thenReturn(false);

        assertThatThrownBy(() -> service.register(dto))
                .hasMessage(ExceptionMessages.Household.missingDetails())
                .isExactlyInstanceOf(InvalidRequestException.class);

        verify(households, never()).save(any());
    }

    @Test
    void testRegister_CreatesHouseholdWithPolicyAndWallet() {
        Merchant merchant = shop();
        when(users.existsByEmail("owner@mail.bg")).thenReturn(false);
        when(merchants.findAll()).thenReturn(List.of(merchant));
        when(encoder.encode(PASSWORD)).thenReturn("hash");
        doAnswer(a -> withId(a.getArgument(0), HOUSEHOLD_ID)).when(households).save(any());
        doAnswer(a -> withId(a.getArgument(0), OWNER.id())).when(users).save(any());

        AuthUser result = service.register(NEW_HOUSEHOLD);

        assertEquals(new AuthUser(OWNER.id(), HOUSEHOLD_ID, "Owner", Role.OWNER), result);

        ArgumentCaptor<Household> householdCaptor = ArgumentCaptor.forClass(Household.class);
        verify(households, times(1)).save(householdCaptor.capture());
        assertEquals("Home", householdCaptor.getValue().getName());
        assertEquals("1 Main Street", householdCaptor.getValue().getAddress());
        assertThat(householdCaptor.getValue().getInviteCode()).matches("[A-Z2-9]{8}");
        assertEquals(NOW, householdCaptor.getValue().getCreatedAt());

        ArgumentCaptor<Policy> policyCaptor = ArgumentCaptor.forClass(Policy.class);
        verify(policies, times(1)).save(policyCaptor.capture());
        assertEquals(HOUSEHOLD_ID, policyCaptor.getValue().getHouseholdId());
        assertThat(policyCaptor.getValue().getAllowedMerchantIds()).containsExactly(merchant.getId());

        ArgumentCaptor<Wallet> walletCaptor = ArgumentCaptor.forClass(Wallet.class);
        verify(wallets, times(1)).save(walletCaptor.capture());
        assertEquals(HOUSEHOLD_ID, walletCaptor.getValue().getHouseholdId());
        assertThat(walletCaptor.getValue().getBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(walletCaptor.getValue().getHeld()).isEqualByComparingTo(BigDecimal.ZERO);

        ArgumentCaptor<AppUser> userCaptor = ArgumentCaptor.forClass(AppUser.class);
        verify(users, times(1)).save(userCaptor.capture());
        assertEquals("owner@mail.bg", userCaptor.getValue().getEmail());
        assertEquals("hash", userCaptor.getValue().getPasswordHash());
        assertEquals("Owner", userCaptor.getValue().getDisplayName());
        assertEquals(Role.OWNER, userCaptor.getValue().getRole());
        assertEquals(NOW, userCaptor.getValue().getCreatedAt());

        verify(journal, times(1)).audit(HOUSEHOLD_ID, "Owner", "Household created", "Home", null);
        verify(sampleData, never()).fill(any());
    }

    @Test
    void testRegister_FillsSampleDataWhenRequested() {
        UserRegisterDTO dto = new UserRegisterDTO("Owner", "owner@mail.bg", PASSWORD, "Home", "Street", null, true);
        when(users.existsByEmail(dto.email())).thenReturn(false);
        doAnswer(a -> withId(a.getArgument(0), HOUSEHOLD_ID)).when(households).save(any());

        AuthUser result = service.register(dto);

        verify(sampleData, times(1)).fill(result);
    }

    @Test
    void testRegister_JoinsHouseholdAsMember() {
        when(users.existsByEmail(JOIN_HOUSEHOLD.email())).thenReturn(false);
        when(households.findByInviteCode("ABCD2345")).thenReturn(Optional.of(household()));
        when(encoder.encode(PASSWORD)).thenReturn("hash");

        AuthUser result = service.register(JOIN_HOUSEHOLD);

        assertEquals(Role.MEMBER, result.role());
        assertEquals(HOUSEHOLD_ID, result.householdId());
        verify(households, never()).save(any());
        verify(policies, never()).save(any());
        verify(wallets, never()).save(any());
        verify(sampleData, never()).fill(any());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, "Member", "New member", "Joined with an invite code.", null);
    }

    @Test
    void testLogin_ThrowsOnUnknownEmail() {
        when(users.findByEmail("owner@mail.bg")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(LOGIN))
                .hasMessage(ExceptionMessages.Auth.wrongCredentials())
                .isExactlyInstanceOf(WrongCredentialsException.class);
    }

    @Test
    void testLogin_ThrowsOnWrongPassword() {
        AppUser user = appUser(OWNER.id(), "Owner", "owner@mail.bg", Role.OWNER);
        when(users.findByEmail("owner@mail.bg")).thenReturn(Optional.of(user));
        when(encoder.matches(PASSWORD, user.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> service.login(LOGIN))
                .hasMessage(ExceptionMessages.Auth.wrongCredentials())
                .isExactlyInstanceOf(WrongCredentialsException.class);
    }

    @Test
    void testLogin_Successfully() {
        AppUser user = appUser(OWNER.id(), "Owner", "owner@mail.bg", Role.OWNER);
        when(users.findByEmail("owner@mail.bg")).thenReturn(Optional.of(user));
        when(encoder.matches(PASSWORD, user.getPasswordHash())).thenReturn(true);

        assertEquals(OWNER, service.login(LOGIN));
    }

    @Test
    void testMe_ThrowsWhenAccountNoLongerExists() {
        when(users.findById(OWNER.id())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.me(OWNER))
                .hasMessage(ExceptionMessages.Auth.accountNotFound())
                .isExactlyInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void testMe_ReturnsUserDetails() {
        AppUser user = appUser(OWNER.id(), "Owner", "owner@mail.bg", Role.OWNER);
        Household household = household();
        when(users.findById(OWNER.id())).thenReturn(Optional.of(user));
        when(households.findById(HOUSEHOLD_ID)).thenReturn(Optional.of(household));

        UserDetailsDTO expected = new UserDetailsDTO(OWNER.id(), "Owner", "owner@mail.bg", Role.OWNER,
                household.getName(), household.getAddress());
        assertEquals(expected, service.me(OWNER));
    }

    @Test
    void testHousehold_ShowsInviteCodeToOwner() {
        Household household = household();
        when(households.findById(HOUSEHOLD_ID)).thenReturn(Optional.of(household));
        when(users.findByHouseholdIdOrderById(HOUSEHOLD_ID)).thenReturn(List.of(
                appUser(OWNER.id(), "Owner", "owner@mail.bg", Role.OWNER),
                appUser(MEMBER.id(), "Member", "member@mail.bg", Role.MEMBER)));

        HouseholdDetailsDTO result = service.household(OWNER);

        assertEquals(household.getInviteCode(), result.inviteCode());
        assertEquals(2, result.members().size());
        assertEquals("Member", result.members().get(1).name());
    }

    @Test
    void testHousehold_HidesInviteCodeFromMember() {
        when(households.findById(HOUSEHOLD_ID)).thenReturn(Optional.of(household()));
        when(users.findByHouseholdIdOrderById(HOUSEHOLD_ID)).thenReturn(List.of());

        assertNull(service.household(MEMBER).inviteCode());
    }

    @Test
    void testUpdateHousehold_ThrowsForMember() {
        UpdateHouseholdDTO dto = new UpdateHouseholdDTO("New home", "2 Main Street", PASSWORD);

        assertThatThrownBy(() -> service.updateHousehold(MEMBER, dto))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);

        verify(passwords, never()).confirm(any(), anyString());
    }

    @Test
    void testUpdateHousehold_ThrowsOnWrongPassword() {
        UpdateHouseholdDTO dto = new UpdateHouseholdDTO("New home", "2 Main Street", "wrong");
        doThrow(new WrongPasswordException(ExceptionMessages.Auth.wrongPassword())).when(passwords).confirm(OWNER, "wrong");

        assertThatThrownBy(() -> service.updateHousehold(OWNER, dto))
                .hasMessage(ExceptionMessages.Auth.wrongPassword())
                .isExactlyInstanceOf(WrongPasswordException.class);

        verify(households, never()).findById(any());
    }

    @Test
    void testUpdateHousehold_Successfully() {
        Household household = household();
        when(households.findById(HOUSEHOLD_ID)).thenReturn(Optional.of(household));

        service.updateHousehold(OWNER, new UpdateHouseholdDTO(" New home ", " 2 Main Street ", PASSWORD));

        assertEquals("New home", household.getName());
        assertEquals("2 Main Street", household.getAddress());
        verify(passwords, times(1)).confirm(OWNER, PASSWORD);
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Address changed", "2 Main Street", null);
    }
}
