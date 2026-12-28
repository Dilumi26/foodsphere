/**
 * Shared pieces every package uses: the error format and its handler, the exceptions for the
 * common error codes, the clock, and password hashing.
 *
 * <p>The error handler was started in issue #33 (Ridmal) and completed in issue #39 (Dilumi).
 * To send an error, throw a subclass of {@link com.foodsphere.user.common.ApiException}.
 */
package com.foodsphere.user.common;
