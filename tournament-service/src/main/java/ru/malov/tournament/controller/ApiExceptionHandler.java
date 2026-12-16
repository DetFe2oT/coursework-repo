package ru.malov.tournament.controller;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Hidden
@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception exception, Object body, HttpHeaders headers,
                                                              HttpStatusCode status, WebRequest request) {
        if (exception instanceof MethodArgumentNotValidException validation) {
            var problem = ProblemDetail.forStatusAndDetail(status, "Проверьте обязательные поля");
            problem.setProperty("fields", validation.getFieldErrors().stream().map(FieldError::getField).toList());
            body = problem;
        } else if (exception instanceof HttpMessageNotReadableException) {
            body = ProblemDetail.forStatusAndDetail(status, "Проверьте JSON и формат значений");
        } else if (exception instanceof TypeMismatchException) {
            body = ProblemDetail.forStatusAndDetail(status, "Неверное значение параметра запроса");
        }
        return super.handleExceptionInternal(exception, body, headers, status, request);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ProblemDetail conflict() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, "Турнир уже изменён");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail unexpected(Exception exception) {
        logger.error("Ошибка обработки запроса", exception);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Внутренняя ошибка сервиса");
    }
}
