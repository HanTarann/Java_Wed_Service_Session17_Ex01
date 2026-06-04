package ra.edu.security;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;

import java.security.Key;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

public class MovieTicketJwtExample {
    public static void main(String[] args) {
        // (1) Tạo Secret Key
        Key key = Keys.secretKeyFor(SignatureAlgorithm.HS256);

        // (2) Claims
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", 123L);
        claims.put("roles", "USER");

        // (3) Thời gian phát hành và hết hạn
        Date now = new Date();
        Date expiration = new Date(now.getTime() + 3600 * 1000);

        // (4) Tạo JWT
        String jwtToken = Jwts.builder()
                .setClaims(claims)
                .setSubject("user@movieticket.com")
                .setIssuedAt(now)
                .setExpiration(expiration)
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();

        System.out.println("Generated JWT:");
        System.out.println(jwtToken);

        try {
            // Xác thực JWT bằng chính key đã dùng để ký
            Claims claimsBody = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(jwtToken)
                    .getBody();

            String subject = claimsBody.getSubject();
            Long userId = ((Number) claimsBody.get("userId")).longValue();
            String roles = (String) claimsBody.get("roles");

            System.out.println("\nJWT is valid and verified!");
            System.out.println("Subject: " + subject);
            System.out.println("User ID: " + userId);
            System.out.println("Roles: " + roles);

        } catch (Exception e) {
            System.err.println("Invalid JWT: " + e.getMessage());
        }
    }
}
