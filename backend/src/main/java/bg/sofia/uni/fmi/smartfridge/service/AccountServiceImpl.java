package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserLoginDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserRegisterDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.household.UpdateHouseholdDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.UserDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.household.HouseholdDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.household.HouseholdMemberDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.AccountNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongCredentialsException;
import bg.sofia.uni.fmi.smartfridge.exception.household.InvalidInviteCodeException;
import bg.sofia.uni.fmi.smartfridge.exception.user.UserAlreadyExistsException;
import bg.sofia.uni.fmi.smartfridge.model.AppUser;
import bg.sofia.uni.fmi.smartfridge.model.Household;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;
import bg.sofia.uni.fmi.smartfridge.model.payment.Wallet;
import bg.sofia.uni.fmi.smartfridge.repository.AppUserRepository;
import bg.sofia.uni.fmi.smartfridge.repository.HouseholdRepository;
import bg.sofia.uni.fmi.smartfridge.repository.MerchantRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.WalletRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.PasswordCheck;
import bg.sofia.uni.fmi.smartfridge.service.contract.AccountService;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.SampleDataService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Locale;

@Service
@Transactional
public class AccountServiceImpl implements AccountService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository users;
    private final HouseholdRepository households;
    private final PolicyRepository policies;
    private final WalletRepository wallets;
    private final MerchantRepository merchants;
    private final SampleDataService sampleData;
    private final PasswordEncoder encoder;
    private final PasswordCheck passwords;
    private final JournalService journal;
    private final Clock clock;

    public AccountServiceImpl(AppUserRepository users, HouseholdRepository households, PolicyRepository policies,
                              WalletRepository wallets, MerchantRepository merchants, SampleDataService sampleData,
                              PasswordEncoder encoder, PasswordCheck passwords, JournalService journal, Clock clock) {
        this.users = users;
        this.households = households;
        this.policies = policies;
        this.wallets = wallets;
        this.merchants = merchants;
        this.sampleData = sampleData;
        this.encoder = encoder;
        this.passwords = passwords;
        this.journal = journal;
        this.clock = clock;
    }

    @Override
    public AuthUser register(UserRegisterDTO request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw new UserAlreadyExistsException(ExceptionMessages.User.userAlreadyExists());
        }
        boolean joining = request.inviteCode() != null && !request.inviteCode().isBlank();
        Household household = joining
                ? households.findByInviteCode(request.inviteCode().trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> new InvalidInviteCodeException(ExceptionMessages.Household.invalidInviteCode()))
                : createHousehold(request);

        AppUser user = new AppUser();
        user.setHouseholdId(household.getId());
        user.setEmail(email);
        user.setPasswordHash(encoder.encode(request.password()));
        user.setDisplayName(request.name().trim());
        user.setRole(joining ? Role.MEMBER : Role.OWNER);
        user.setCreatedAt(clock.instant());
        users.save(user);

        AuthUser auth = auth(user);
        journal.audit(household.getId(), user.getDisplayName(), joining ? "New member" : "Household created",
                joining ? "Joined with an invite code." : household.getName(), null);
        if (!joining && request.sampleData()) {
            sampleData.fill(auth);
        }
        return auth;
    }

    @Transactional(readOnly = true)
    @Override
    public AuthUser login(UserLoginDTO request) {
        return users.findByEmail(request.email().trim().toLowerCase(Locale.ROOT))
                .filter(user -> encoder.matches(request.password(), user.getPasswordHash()))
                .map(AccountServiceImpl::auth)
                .orElseThrow(() -> new WrongCredentialsException(ExceptionMessages.Auth.wrongCredentials()));
    }

    @Transactional(readOnly = true)
    @Override
    public UserDetailsDTO me(AuthUser auth) {
        AppUser user = users.findById(auth.id()).orElseThrow(() ->
                new AccountNotFoundException(ExceptionMessages.Auth.accountNotFound()));
        Household household = households.findById(user.getHouseholdId()).orElseThrow();
        return UserDetailsDTO.from(user, household);
    }

    @Transactional(readOnly = true)
    @Override
    public HouseholdDetailsDTO household(AuthUser user) {
        Household household = households.findById(user.householdId()).orElseThrow();
        return new HouseholdDetailsDTO(household.getName(), household.getAddress(),
                user.role() == Role.OWNER ? household.getInviteCode() : null,
                users.findByHouseholdIdOrderById(user.householdId()).stream().map(HouseholdMemberDTO::from).toList());
    }

    @Override
    public void updateHousehold(AuthUser user, UpdateHouseholdDTO request) {
        user.requireOwner();
        passwords.confirm(user, request.password());
        Household household = households.findById(user.householdId()).orElseThrow();
        household.setName(request.name().trim());
        household.setAddress(request.address().trim());
        journal.audit(user.householdId(), user.name(), "Address changed", household.getAddress(), null);
    }

    private Household createHousehold(UserRegisterDTO request) {
        if (request.householdName() == null || request.householdName().isBlank()
                || request.address() == null || request.address().isBlank()) {
            throw new InvalidRequestException(ExceptionMessages.Household.missingDetails());
        }
        Household household = new Household();
        household.setName(request.householdName().trim());
        household.setAddress(request.address().trim());
        household.setInviteCode(newCode());
        household.setCreatedAt(clock.instant());
        households.save(household);

        policies.save(PolicyServiceImpl.defaults(household, merchants.findAll()));
        Wallet wallet = new Wallet();
        wallet.setHouseholdId(household.getId());
        wallet.setBalance(BigDecimal.ZERO);
        wallet.setHeld(BigDecimal.ZERO);
        wallets.save(wallet);
        return household;
    }

    private static String newCode() {
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 8; i++) {
            code.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    private static AuthUser auth(AppUser user) {
        return new AuthUser(user.getId(), user.getHouseholdId(), user.getDisplayName(), user.getRole());
    }
}
