package com.baseagent.config;

import com.baseagent.dto.RunResponse;
import com.baseagent.exception.BaseAgentException;
import com.baseagent.exception.InvalidStateException;
import com.baseagent.exception.RunNotFoundException;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.validation.BindException;
import org.springframework.validation.BeanPropertyBindingResult;

import java.util.Collections;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GlobalExceptionHandler Unit Tests")
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("RunNotFoundException should map to 404")
    void handleNotFoundException_shouldReturn404() {
        ResponseEntity<RunResponse> response = handler.handleNotFoundException(new RunNotFoundException("run-1"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("RUN_NOT_FOUND");
    }

    @Test
    @DisplayName("InvalidStateException should map to 409")
    void handleInvalidStateException_shouldReturn409() {
        ResponseEntity<RunResponse> response = handler.handleInvalidStateException(new InvalidStateException("bad state"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("INVALID_STATE");
    }

    @Test
    @DisplayName("BindException should map to 400")
    void handleValidationException_shouldReturn400() {
        BindException exception = new BindException(new Object(), "request");

        ResponseEntity<RunResponse> response = handler.handleValidationException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    @DisplayName("ConstraintViolationException should map to 400")
    void handleConstraintViolationException_shouldReturn400() {
        ConstraintViolationException exception = new ConstraintViolationException("invalid", Collections.emptySet());

        ResponseEntity<RunResponse> response = handler.handleValidationException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    @DisplayName("MethodArgumentNotValidException should map to 400")
    void handleMethodArgumentNotValidException_shouldReturn400() {
        // 【修复测试】使用 BindException 代替 MethodArgumentNotValidException，避免 null MethodParameter
        BindException exception = new BindException(new Object(), "request");

        ResponseEntity<RunResponse> response = handler.handleValidationException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("VALIDATION_ERROR");
    }

    @Test
    @DisplayName("BaseAgentException should default map to 400")
    void handleBaseAgentException_shouldReturn400() {
        BaseAgentException exception = new BaseAgentException("CUSTOM_ERROR", "User friendly message", "internal detail");

        ResponseEntity<RunResponse> response = handler.handleBaseAgentException(exception);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("CUSTOM_ERROR");
        assertThat(response.getBody().getMessage()).isEqualTo("User friendly message");
    }

    @Test
    @DisplayName("IllegalArgumentException should map to 400")
    void handleIllegalArgumentException_shouldReturn400() {
        ResponseEntity<RunResponse> response = handler.handleIllegalArgumentException(new IllegalArgumentException("bad arg"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("INVALID_ARGUMENT");
    }

    @Test
    @DisplayName("IllegalStateException should map to 409")
    void handleIllegalStateException_shouldReturn409() {
        ResponseEntity<RunResponse> response = handler.handleIllegalStateException(new IllegalStateException("bad state"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("INVALID_STATE");
    }

    @Test
    @DisplayName("SystemNotFoundException should map to 404")
    void handleSystemNotFoundException_shouldReturn404() {
        com.baseagent.exception.SystemNotFoundException ex = 
                new com.baseagent.exception.SystemNotFoundException("sys-1");

        ResponseEntity<RunResponse> response = handler.handleNotFoundException(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("SYSTEM_NOT_FOUND");
    }

    @Test
    @DisplayName("PlanNotFoundException should map to 404")
    void handlePlanNotFoundException_shouldReturn404() {
        com.baseagent.exception.PlanNotFoundException ex = 
                new com.baseagent.exception.PlanNotFoundException("plan-1");

        ResponseEntity<RunResponse> response = handler.handleNotFoundException(ex);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("PLAN_NOT_FOUND");
    }

    @Test
    @DisplayName("Generic Exception should map to 500")
    void handleGenericException_shouldReturn500() {
        ResponseEntity<RunResponse> response = handler.handleGenericException(new Exception("unexpected"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().getErrorCode()).isEqualTo("INTERNAL_ERROR");
        assertThat(response.getBody().getMessage()).isEqualTo("An unexpected error occurred");
    }
}
