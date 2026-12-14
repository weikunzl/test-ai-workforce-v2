package com.tw.auction.configration.config;

import com.tw.auction.authentication.InvalidCredentialsException;
import com.tw.auction.configration.error.ErrorCode;
import com.tw.auction.configration.error.ErrorResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import javax.persistence.EntityNotFoundException;
import javax.validation.ConstraintViolationException;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.UNAUTHORIZED;

@Slf4j
@RestControllerAdvice
public class ControllerAdvice {

    /** 请求结构有问题（不是 JSON、缺字段、格式不符）时的统一文案：固定值，不回显任何请求内容。 */
    static final String MALFORMED_REQUEST_MESSAGE = "请求格式不正确";

    @ExceptionHandler(Throwable.class)
    public ResponseEntity<ErrorResult> handleOtherException(Throwable e) {
        ErrorResult errorResult = new ErrorResult(ErrorCode.UNKNOWN, e.getMessage());
        return new ResponseEntity<>(errorResult, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /** 邮箱不存在、密码错误、账号停用都走这里：文案由异常自带，三种失败对外完全一致。 */
    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ErrorResult> handleInvalidCredentialsException(InvalidCredentialsException e) {
        return new ResponseEntity<>(new ErrorResult(ErrorCode.INVALID_CREDENTIALS, e.getMessage()), UNAUTHORIZED);
    }

    /**
     * 请求读不出来或不合结构 → 400。日志只记异常类型和出错的字段名，不记字段值、不记异常消息：
     * 这两类异常的消息里带着请求原文（比如整个 JSON 体）。
     */
    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class,
            BindException.class, HttpMediaTypeNotSupportedException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class, ConstraintViolationException.class})
    public ResponseEntity<ErrorResult> handleBadRequest(Exception e) {
        log.warn("请求格式不正确 type={} fields={}", e.getClass().getSimpleName(), fieldNames(e));
        return new ResponseEntity<>(new ErrorResult(ErrorCode.INVALID_PARAMETER, messageOf(e)), BAD_REQUEST);
    }

    private static String messageOf(Exception e) {
        if (e instanceof BindException) {
            FieldError fieldError = ((BindException) e).getBindingResult().getFieldError();
            if (fieldError != null) {
                return fieldError.getDefaultMessage();
            }
        } else if (e instanceof ConstraintViolationException) {
            return ((ConstraintViolationException) e).getConstraintViolations().stream()
                    .map(violation -> violation.getMessage())
                    .sorted()
                    .findFirst()
                    .orElse(MALFORMED_REQUEST_MESSAGE);
        }
        return MALFORMED_REQUEST_MESSAGE;
    }

    private static String fieldNames(Exception e) {
        if (e instanceof BindException) {
            return ((BindException) e).getBindingResult().getFieldErrors().stream()
                    .map(FieldError::getField)
                    .distinct()
                    .collect(Collectors.joining(","));
        }
        if (e instanceof ConstraintViolationException) {
            return ((ConstraintViolationException) e).getConstraintViolations().stream()
                    .map(violation -> violation.getPropertyPath().toString())
                    .collect(Collectors.joining(","));
        }
        if (e instanceof MissingServletRequestParameterException) {
            return ((MissingServletRequestParameterException) e).getParameterName();
        }
        if (e instanceof MethodArgumentTypeMismatchException) {
            return ((MethodArgumentTypeMismatchException) e).getName();
        }
        return "";
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ErrorResult> handleEntityNotFoundException(EntityNotFoundException e) {
        return new ResponseEntity<>(new ErrorResult(ErrorCode.NOT_FOUND,
                e.getMessage()), NOT_FOUND);
    }
}
