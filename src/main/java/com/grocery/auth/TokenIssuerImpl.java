package com.grocery.auth;

import com.grocery.auth.domain.AccessTokenClaims;
import com.grocery.auth.domain.AdminRole;
import com.grocery.common.security.SecretTokens;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;

/** Nối dây: dữ liệu claim do {@link AccessTokenClaims}, mã hoá thẻ do {@link SecretTokens}. */
@Service
class TokenIssuerImpl implements TokenIssuer {

	private final SecureRandom random = new SecureRandom();

	private final JwtEncoder encoder;

	private final AuthProperties properties;

	TokenIssuerImpl(JwtEncoder encoder, AuthProperties properties) {
		this.encoder = encoder;
		this.properties = properties;
	}

	@Override
	public String accessToken(long accountId, AdminRole role, UUID sessionId, Instant now) {
		var claims = AccessTokenClaims.build(properties.jwt().issuer(), accountId, role, sessionId,
				UUID.randomUUID().toString(), now, properties.jwt().accessTtl());
		JwtClaimsSet set = JwtClaimsSet.builder().claims(c -> c.putAll(claims)).build();
		JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).type("JWT").build();
		return encoder.encode(JwtEncoderParameters.from(header, set)).getTokenValue();
	}

	@Override
	public long accessTtlSeconds() {
		return properties.jwt().accessTtl().toSeconds();
	}

	@Override
	public String newRefreshToken() {
		byte[] bytes = new byte[SecretTokens.BYTES];
		random.nextBytes(bytes);
		return SecretTokens.encode(bytes);
	}

}
