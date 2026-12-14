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

/**
 * Options for verifying a Firebase Phone Number Verification token.
 */
public final class VerifyPhoneNumberTokenOptions {

  private final boolean acceptTestTokens;

  private VerifyPhoneNumberTokenOptions(Builder builder) {
    this.acceptTestTokens = builder.acceptTestTokens;
  }

  /**
   * Returns whether test-mode tokens ({@code "test_number": true}) are accepted. Defaults to
   * {@code false}.
   *
   * @return {@code true} if test-mode tokens are accepted, {@code false} otherwise.
   */
  public boolean acceptTestTokens() {
    return acceptTestTokens;
  }

  /**
   * Creates a new {@link Builder}.
   *
   * @return A new {@link Builder} instance.
   */
  public static Builder builder() {
    return new Builder();
  }

  /**
   * Builder for {@link VerifyPhoneNumberTokenOptions}.
   */
  public static final class Builder {

    private boolean acceptTestTokens;

    private Builder() {}

    /**
     * Sets whether to accept test-mode tokens (tokens containing {@code "test_number": true}).
     * Enable only during development and testing.
     *
     * @param acceptTestTokens Set to {@code true} to accept test-mode tokens.
     * @return This builder.
     */
    public Builder setAcceptTestTokens(boolean acceptTestTokens) {
      this.acceptTestTokens = acceptTestTokens;
      return this;
    }

    /**
     * Builds a new {@link VerifyPhoneNumberTokenOptions} instance.
     *
     * @return A new {@link VerifyPhoneNumberTokenOptions} instance.
     */
    public VerifyPhoneNumberTokenOptions build() {
      return new VerifyPhoneNumberTokenOptions(this);
    }
  }
}
