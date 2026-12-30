package com.foodsphere.user.application;

import com.foodsphere.user.common.ApiException;
import org.springframework.http.HttpStatus;

/** {@code 400 VALIDATION_FAILED}: {@code ?sort=} names a field the list cannot be sorted by. */
public class InvalidSortException extends ApiException {

    public InvalidSortException() {
        super(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED",
                "Applications can be sorted by submittedAt or reviewedAt only.");
    }
}
