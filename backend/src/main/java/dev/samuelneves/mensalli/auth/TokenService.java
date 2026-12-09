package dev.samuelneves.mensalli.auth;

import dev.samuelneves.mensalli.common.CurrentUser;
import dev.samuelneves.mensalli.config.MensalliProperties;
import dev.samuelneves.mensalli.usuario.Usuario;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class TokenService {

    private final JwtEncoder encoder;
    private final MensalliProperties props;

    public TokenService(JwtEncoder encoder, MensalliProperties props) {
        this.encoder = encoder;
        this.props = props;
    }

    public String gerar(Usuario usuario) {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("mensalli")
                .issuedAt(agora)
                .expiresAt(agora.plus(Duration.ofHours(props.jwtExpirationHours())))
                .subject(usuario.getId().toString())
                .claim(CurrentUser.CLAIM_TENANT, usuario.getTenantId().toString())
                .claim("nome", usuario.getNome())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
