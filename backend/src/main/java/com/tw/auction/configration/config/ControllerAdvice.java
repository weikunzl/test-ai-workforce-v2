package com.tw.auction.configration.config;

import com.tw.auction.configration.error.ErrorCode;
import com.tw.auction.configration.error.ErrorResult;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import javax.persistence.EntityNotFoundException;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestControllerAdvice
public class ControllerAdvice {

    @ExceptionHandler(Throwable.class)
    public ResponseEntity<ErrorResult> handleOtherException(Throwable e) {
        ErrorResult errorResult = new ErrorResult(ErrorCode.UNKNOWN, e.getMessage());
        return new ResponseEntity<>(errorResult, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ErrorResult> handleEntityNotFoundException(EntityNotFoundException e) {
        return new ResponseEntity<>(new ErrorResult(ErrorCode.NOT_FOUND,
                e.getMessage()), NOT_FOUND);
    }
}
