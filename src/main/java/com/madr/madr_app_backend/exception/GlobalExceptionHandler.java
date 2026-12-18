package com.madr.madr_app_backend.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.mapping.PropertyReferenceException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(RomancistaNotFoundException.class)
    public ProblemDetail handleNotFound(RomancistaNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Romancista não encontrado");
        problem.setType(URI.create("https://madr.com/errors/not-found"));
        return problem;
    }

    @ExceptionHandler(RomancistaConflictException.class)
    public ProblemDetail handleConflict(RomancistaConflictException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Conflito de dados");
        problem.setType(URI.create("https://madr.com/errors/conflict"));
        return problem;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        Map<String, Set<String>> invalidFields = new TreeMap<>();
        adicionarErrosDeCampo(invalidFields, ex.getBindingResult().getFieldErrors());
        return handleExceptionInternal(ex, criarProblemDeValidacao(invalidFields), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        Map<String, Set<String>> invalidFields = new TreeMap<>();

        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            if (result instanceof ParameterErrors beanErrors) {
                adicionarErrosDeCampo(invalidFields, beanErrors.getFieldErrors());
            } else {
                String paramName = Objects.requireNonNullElse(result.getMethodParameter().getParameterName(), "param");
                for (MessageSourceResolvable error : result.getResolvableErrors()) {
                    invalidFields.computeIfAbsent(paramName, k -> new TreeSet<>())
                            .add(Objects.requireNonNullElse(error.getDefaultMessage(), "Valor inválido"));
                }
            }
        }

        return handleExceptionInternal(ex, criarProblemDeValidacao(invalidFields), headers, status, request);
    }

    @ExceptionHandler(LivroNotFoundException.class)
    public ProblemDetail handleLivroNotFound(LivroNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Livro não encontrado");
        problem.setType(URI.create("https://madr.com/errors/not-found"));
        return problem;
    }

    @ExceptionHandler(LivroConflictException.class)
    public ProblemDetail handleLivroConflict(LivroConflictException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Conflito de dados");
        problem.setType(URI.create("https://madr.com/errors/conflict"));

        return problem;
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex) {
        log.error("Violação inesperada de integridade no banco de dados", ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "Operação não permitida pois viola restrição de integridade no banco de dados"
        );
        problem.setTitle("Conflito de dados");
        problem.setType(URI.create("https://madr.com/errors/conflict"));
        return problem;
    }

    @ExceptionHandler(PropertyReferenceException.class)
    public ProblemDetail handleInvalidSortProperty(PropertyReferenceException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Propriedade de ordenação inválida: '" + ex.getPropertyName() + "'"
        );
        problem.setTitle("Parâmetro de ordenação inválido");
        problem.setType(URI.create("https://madr.com/errors/bad-request"));
        return problem;
    }

    @ExceptionHandler(ContaNotFoundException.class)
    public ProblemDetail handleContaNotFound(ContaNotFoundException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Conta não encontrada");
        problem.setType(URI.create("https://madr.com/errors/not-found"));
        return problem;
    }

    @ExceptionHandler(ContaConflictException.class)
    public ProblemDetail handleContaConflict(ContaConflictException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problem.setTitle("Conflito de dados");
        problem.setType(URI.create("https://madr.com/errors/conflict"));
        return problem;
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ProblemDetail handleBadCredentials(BadCredentialsException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, ex.getMessage());
        problem.setTitle("Não autenticado");
        problem.setType(URI.create("https://madr.com/errors/unauthorized"));
        return problem;
    }


    private void adicionarErrosDeCampo(Map<String, Set<String>> invalidFields, List<FieldError> fieldErrors) {
        for (FieldError error : fieldErrors) {
            invalidFields.computeIfAbsent(error.getField(), k -> new TreeSet<>())
                    .add(Objects.requireNonNullElse(error.getDefaultMessage(), "Valor inválido"));
        }
    }

    private ProblemDetail criarProblemDeValidacao(Map<String, Set<String>> invalidFields) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Dados de entrada inválidos");
        problem.setTitle("Erro de validação");
        problem.setType(URI.create("https://madr.com/errors/bad-request"));
        problem.setProperty("invalidFields", invalidFields);
        return problem;
    }
}
