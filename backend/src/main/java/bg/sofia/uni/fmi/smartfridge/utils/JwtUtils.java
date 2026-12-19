package bg.sofia.uni.fmi.smartfridge.utils;

import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Component
public class JwtUtils {

    private final JwtEncoder encoder;
    private final Clock clock;
    private final Duration ttl;

    public JwtUtils(JwtEncoder encoder, Clock clock, @Value("${app.jwt.ttl-hours}") long ttlHours) {
        this.encoder = encoder;
        this.clock = clock;
        this.ttl = Duration.ofHours(ttlHours);
    }

    /**
     * Issues an access token for a user.
     *
     * <p>The token is signed with HS256 and contains the id of the user as subject and the household, the name and
     * the role as claims.</p>
     *
     * @param user the user
     * @return the signed token
     */
    public String issue(AuthUser user) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(Constants.JWT_ISSUER)
                .subject(user.id().toString())
                .claim("household", user.householdId().toString())
                .claim("name", user.name())
                .claim("role", user.role().name())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
