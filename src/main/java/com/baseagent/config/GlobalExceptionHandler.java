package com.baseagent.config;

import com.baseagent.dto.RunResponse;
import com.baseagent.exception.BaseAgentException;
import com.baseagent.exception.InvalidStateException;
import com.baseagent.exception.PlanNotFoundException;
import com.baseagent.exception.RunNotFoundException;
import com.baseagent.exception.SystemNotFoundException;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器
 * 统一处理错误响应，防止信息泄露
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            BindException.class,
            ConstraintViolationException.class
    })
    public ResponseEntity<RunResponse> handleValidationException(Exception e) {
        log.warn("Validation failed: {}", e.getMessage());

        return ResponseEntity.badRequest()
                .body(RunResponse.builder()
                        .status("error")
                        .errorCode("VALIDATION_ERROR")
                        .message("Invalid request parameters")
                        .build());
    }

    @ExceptionHandler({
            RunNotFoundException.class,
            SystemNotFoundException.class,
            PlanNotFoundException.class
    })
    public ResponseEntity<RunResponse> handleNotFoundException(BaseAgentException e) {
        log.warn("Resource not found: code={}, message={}", e.getErrorCode(), e.getMessage());

        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(RunResponse.builder()
                        .status("error")
                        .errorCode(e.getErrorCode())
                        .message(e.getUserMessage())
                        .build());
    }

    @ExceptionHandler(InvalidStateException.class)
    public ResponseEntity<RunResponse> handleInvalidStateException(InvalidStateException e) {
        log.warn("Invalid state: {}", e.getMessage());

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(RunResponse.builder()
                        .status("error")
                        .errorCode(e.getErrorCode())
                        .message(e.getUserMessage())
                        .build());
    }

    @ExceptionHandler(BaseAgentException.class)
    public ResponseEntity<RunResponse> handleBaseAgentException(BaseAgentException e) {
        log.warn("Business exception: code={}, message={}", e.getErrorCode(), e.getMessage());

        return ResponseEntity.badRequest()
                .body(RunResponse.builder()
                        .status("error")
                        .errorCode(e.getErrorCode())
                        .message(e.getUserMessage())
                        .build());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<RunResponse> handleIllegalArgumentException(IllegalArgumentException e) {
        log.warn("Invalid argument: {}", e.getMessage());

        return ResponseEntity.badRequest()
                .body(RunResponse.builder()
                        .status("error")
                        .errorCode("INVALID_ARGUMENT")
                        .message("Invalid request parameters")
                        .build());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<RunResponse> handleIllegalStateException(IllegalStateException e) {
        log.error("Illegal state: {}", e.getMessage(), e);

        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(RunResponse.builder()
                        .status("error")
                        .errorCode("INVALID_STATE")
                        .message("Operation not allowed in current state")
                        .build());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<RunResponse> handleGenericException(Exception e) {
        log.error("Unexpected error: {}", e.getMessage(), e);

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(RunResponse.builder()
                        .status("error")
                        .errorCode("INTERNAL_ERROR")
                        .message("An unexpected error occurred")
                        .build());
    }
}
