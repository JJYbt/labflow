package com.labflow.error;

import java.util.Map;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.http.converter.HttpMessageNotReadableException;

@RestControllerAdvice
public class Errors {
    @ExceptionHandler(ApiException.class) ResponseEntity<?> api(ApiException e) { return ResponseEntity.status(e.status).body(Map.of("message",e.getMessage())); }
    @ExceptionHandler({MethodArgumentNotValidException.class,HttpMessageNotReadableException.class,IllegalArgumentException.class,
        MethodArgumentTypeMismatchException.class,MissingServletRequestParameterException.class})
    ResponseEntity<?> validation(Exception e) { return ResponseEntity.badRequest().body(Map.of("message","请检查输入内容、日期和必填项")); }
    @ExceptionHandler(MaxUploadSizeExceededException.class) ResponseEntity<?> size(Exception e) { return ResponseEntity.badRequest().body(Map.of("message","图片不能超过 5 MB")); }
    @ExceptionHandler(DataAccessException.class) ResponseEntity<?> database(DataAccessException e) {
        LoggerFactory.getLogger(Errors.class).error("Database operation failed",e);
        return ResponseEntity.status(409).body(Map.of("message","操作未完成：数据已变化或不满足约束，请刷新后重试"));
    }
    @ExceptionHandler({org.springframework.web.servlet.resource.NoResourceFoundException.class,
        org.springframework.web.servlet.NoHandlerFoundException.class})
    ResponseEntity<?> notFound(Exception e) {
        return ResponseEntity.status(404).body(Map.of("message","请求的资源不存在"));
    }
    @ExceptionHandler(Exception.class) ResponseEntity<?> unexpected(Exception e) {
        LoggerFactory.getLogger(Errors.class).error("Request failed",e);
        return ResponseEntity.internalServerError().body(Map.of("message","服务暂时不可用，请稍后重试"));
    }
}
