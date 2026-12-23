/**
 * Issuing and checking access tokens (ADR 0013, agreement §5; Ridmal, issue #32).
 *
 * <p>{@link com.foodsphere.user.jwt.JwtService} is the entry point. Login and refresh call
 * {@code createAccessToken}; anything that receives a token calls {@code verify}.
 */
package com.foodsphere.user.jwt;
