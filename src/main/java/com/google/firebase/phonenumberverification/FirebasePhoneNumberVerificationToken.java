/*
 * Copyright 2026 Google LLC
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.google.firebase.phonenumberverification;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import java.util.List;
import java.util.Map;

/**
 * Represents a verified Firebase Phone Number Verification token.
 */
public class FirebasePhoneNumberVerificationToken {
  private final Map<String, Object> claims;

  /**
   * Create an instance of {@link FirebasePhoneNumberVerificationToken} from a map of JWT claims.
   *
   * @param claims A map of JWT claims.
   */
  public FirebasePhoneNumberVerificationToken(Map<String, Object> claims) {
    checkNotNull(claims, "Claims map must not be null");
    checkArgument(claims.containsKey("sub"), "Claims map must contain sub");
    this.claims = ImmutableMap.copyOf(claims);
  }

  /**
   * Returns the issuer identifier for the issuer of the response.
   */
  public String getIssuer() {
    return (String) claims.get("iss");
  }

  /**
   * Returns the phone number of the user.
   * This corresponds to the 'sub' claim in the JWT.
   */
  public String getPhoneNumber() {
    return (String) claims.get("sub");
  }

  /**
   * Returns the audience for which this token is intended.
   */
  public List<String> getAudience() {
    Object audience = claims.get("aud");
    if (audience instanceof String) {
      return ImmutableList.of((String) audience);
    } else if (audience instanceof List) {
      @SuppressWarnings("unchecked")
      List<String> audienceList = (List<String>) audience;
      return ImmutableList.copyOf(audienceList);
    }
    return ImmutableList.of();
  }

  /**
   * Returns the expiration time in seconds since the Unix epoch.
   */
  public long getExpirationTime() {
    Object exp = claims.get("exp");
    if (exp instanceof java.util.Date) {
      return ((java.util.Date) exp).getTime() / 1000L;
    }
    return exp instanceof Number ? ((Number) exp).longValue() : 0L;
  }

  /**
   * Returns the issued-at time in seconds since the Unix epoch.
   */
  public long getIssuedAt() {
    Object iat = claims.get("iat");
    if (iat instanceof java.util.Date) {
      return ((java.util.Date) iat).getTime() / 1000L;
    }
    return iat instanceof Number ? ((Number) iat).longValue() : 0L;
  }

  /**
   * Returns whether this token was issued in test mode ({@code "test_number": true}).
   *
   * @return {@code true} if the token was issued in test mode, {@code false} otherwise.
   */
  public boolean isTestNumber() {
    return Boolean.TRUE.equals(claims.get("test_number"));
  }

  /**
   * Returns the entire map of claims.
   */
  public Map<String, Object> getClaims() {
    return claims;
  }
}
