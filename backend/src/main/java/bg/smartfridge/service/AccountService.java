package bg.smartfridge.service;

import bg.smartfridge.domain.AppUser;
import bg.smartfridge.domain.Household;
import bg.smartfridge.domain.Role;
import bg.smartfridge.domain.Wallet;
import bg.smartfridge.repo.AppUserRepository;
import bg.smartfridge.repo.HouseholdRepository;
import bg.smartfridge.repo.MerchantRepository;
import bg.smartfridge.repo.PolicyRepository;
import bg.smartfridge.repo.WalletRepository;
import bg.smartfridge.security.AuthUser;
import bg.smartfridge.web.Requests;
import bg.smartfridge.web.Views;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.Clock;
import java.util.Locale;

/** Регистрация, вход и данни за домакинството. */
@Service
@Transactional
public class AccountService {

    // Без букви и цифри, които се бъркат при преписване.
    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository users;
    private final HouseholdRepository households;
    private final PolicyRepository policies;
    private final WalletRepository wallets;
    private final MerchantRepository merchants;
    private final SampleData sampleData;
    private final PasswordEncoder encoder;
    private final PasswordCheck passwords;
    private final JournalService journal;
    private final Clock clock;

    public AccountService(AppUserRepository users, HouseholdRepository households, PolicyRepository policies,
                          WalletRepository wallets, MerchantRepository merchants, SampleData sampleData,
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

    public AuthUser register(Requests.Register request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(email)) {
            throw BusinessException.conflict("Вече има профил с този имейл. Влезте с него.");
        }
        boolean joining = request.inviteCode() != null && !request.inviteCode().isBlank();
        Household household = joining
                ? households.findByInviteCode(request.inviteCode().trim().toUpperCase(Locale.ROOT))
                .orElseThrow(() -> BusinessException.invalid("Няма домакинство с този код."))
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
        journal.audit(household.getId(), user.getDisplayName(), joining ? "Нов член" : "Създадено домакинство",
                joining ? "Присъедини се с код за покана." : household.getName(), null);
        if (!joining && request.sampleData()) {
            sampleData.fill(auth);
        }
        return auth;
    }

    @Transactional(readOnly = true)
    public AuthUser login(Requests.Login request) {
        return users.findByEmail(request.email().trim().toLowerCase(Locale.ROOT))
                .filter(user -> encoder.matches(request.password(), user.getPasswordHash()))
                .map(AccountService::auth)
                .orElseThrow(() -> new BusinessException(HttpStatus.UNAUTHORIZED, "Грешен имейл или парола."));
    }

    @Transactional(readOnly = true)
    public Views.Me me(AuthUser auth) {
        AppUser user = users.findById(auth.id()).orElseThrow(() ->
                new BusinessException(HttpStatus.UNAUTHORIZED, "Профилът вече не съществува."));
        Household household = households.findById(user.getHouseholdId()).orElseThrow();
        return new Views.Me(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole(), household.getName(),
                household.getAddress());
    }

    @Transactional(readOnly = true)
    public Views.HouseholdView household(AuthUser user) {
        Household household = households.findById(user.householdId()).orElseThrow();
        return new Views.HouseholdView(household.getName(), household.getAddress(),
                user.role() == Role.OWNER ? household.getInviteCode() : null,
                users.findByHouseholdIdOrderById(user.householdId()).stream().map(member ->
                        new Views.Member(member.getId(), member.getDisplayName(), member.getEmail(), member.getRole())).toList());
    }

    public void updateHousehold(AuthUser user, Requests.UpdateHousehold request) {
        user.requireOwner();
        passwords.confirm(user, request.password());
        Household household = households.findById(user.householdId()).orElseThrow();
        household.setName(request.name().trim());
        household.setAddress(request.address().trim());
        journal.audit(user.householdId(), user.name(), "Променен адрес", household.getAddress(), null);
    }

    private Household createHousehold(Requests.Register request) {
        if (request.householdName() == null || request.householdName().isBlank()
                || request.address() == null || request.address().isBlank()) {
            throw BusinessException.invalid("Въведете име на домакинството и адрес за доставка.");
        }
        Household household = new Household();
        household.setName(request.householdName().trim());
        household.setAddress(request.address().trim());
        household.setInviteCode(newCode());
        household.setCreatedAt(clock.instant());
        households.save(household);

        policies.save(PolicyService.defaults(household, merchants.findAll()));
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
