package com.umc.dopamine.global.exception;

import static org.assertj.core.api.Assertions.assertThat;

import com.umc.dopamine.global.response.ApiResponse;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void badlyEncodedQueryParameterIsInvalidInputNotServerError() {
        ResponseEntity<ApiResponse<Void>> response = handler.handleInvalidParameterEncoding(
                new InvalidParameterException("Character decoding failed."));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody().code()).isEqualTo("INVALID_INPUT");
        assertThat(response.getBody().data()).isNull();
    }
}
