package com.grocery.common.error;

import com.grocery.common.web.TraceIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSource;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Nối dây: bắt mọi ngoại lệ của tầng web → dựng body lỗi chung (contracts/error-response.md).
 * Mọi quyết định (mã lý do, thông điệp, cấu trúc body) nằm ở các hàm pure
 * {@link ConstraintReasonMapper}, {@link MessageTemplates}, {@link ApiErrorFactory}.
 * <p>
 * Không bao giờ đưa giá trị người dùng nhập hay chi tiết nội bộ (stack trace, SQL, tên lớp) vào
 * phản hồi; lỗi 5xx được ghi log đầy đủ kèm traceId.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private final MessageSource messages;

	public GlobalExceptionHandler(MessageSource messages) {
		this.messages = messages;
	}

	// ---------------------------------------------------------------- lỗi validate

	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<ConstraintViolationInfo> infos = new ArrayList<>();
		for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
			infos.add(fromFieldError(fe.getField(), fe));
		}
		for (ObjectError oe : ex.getBindingResult().getGlobalErrors()) {
			infos.add(new ConstraintViolationInfo(oe.getObjectName(), oe.getCode(), attributesOf(oe), null));
		}
		return validationFailed(infos, headers, request);
	}

	@Override
	protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<ConstraintViolationInfo> infos = new ArrayList<>();
		for (ParameterValidationResult result : ex.getParameterValidationResults()) {
			String param = result.getMethodParameter().getParameterName();
			for (MessageSourceResolvable error : result.getResolvableErrors()) {
				if (error instanceof FieldError fe) {
					infos.add(fromFieldError(fe.getField(), fe));
					continue;
				}
				ConstraintViolation<?> cv = unwrapViolation(result, error);
				infos.add(cv != null ? fromViolation(param, cv)
						: new ConstraintViolationInfo(param, lastCode(error), Map.of(), null));
			}
		}
		return validationFailed(infos, headers, request);
	}

	@Override
	protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
			HttpStatusCode status, WebRequest request) {
		String field = ex instanceof MethodArgumentTypeMismatchException m ? m.getName() : ex.getPropertyName();
		return validationFailed(List.of(new ConstraintViolationInfo(field, "typeMismatch", Map.of(), null)), headers,
				request);
	}

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return validationFailed(List.of(new ConstraintViolationInfo(ex.getParameterName(), "NotNull", Map.of(), null)),
				headers, request);
	}

	@Override
	protected ResponseEntity<Object> handleMissingServletRequestPart(MissingServletRequestPartException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return validationFailed(List.of(new ConstraintViolationInfo(ex.getRequestPartName(), "NotNull", Map.of(), null)),
				headers, request);
	}

	/** Body multipart hỏng (vd. thiếu boundary). Tệp quá cỡ đi đường khác: lớp cha trả 413. */
	@ExceptionHandler(MultipartException.class)
	ResponseEntity<Object> handleMalformedMultipart(MultipartException ex, WebRequest request) {
		return respond(ErrorCode.MALFORMED_REQUEST, null, List.of(), null, request);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	ResponseEntity<Object> handleConstraintViolation(ConstraintViolationException ex, WebRequest request) {
		List<ConstraintViolationInfo> infos = ex.getConstraintViolations()
			.stream()
			.map(cv -> fromViolation(cv.getPropertyPath().toString(), cv))
			.toList();
		return validationFailed(infos, null, request);
	}

	// ---------------------------------------------------------------- lỗi nghiệp vụ & lỗi bất ngờ

	@ExceptionHandler(BusinessException.class)
	ResponseEntity<Object> handleBusiness(BusinessException ex, WebRequest request) {
		String detail = MessageTemplates.fill(message(ex.errorCode().messageKey(), null), ex.params());
		HttpHeaders headers = new HttpHeaders();
		ErrorHeaders.from(ex.params()).forEach(headers::set);
		List<FieldErrorItem> errors = ex.fieldErrors().stream().map(this::withMessage).toList();
		return respond(ex.errorCode(), detail, errors, headers, request);
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
		log.error("Lỗi không lường trước khi xử lý {}", pathOf(request), ex);
		return respond(ErrorCode.INTERNAL_ERROR, null, List.of(), null, request);
	}

	/** Điểm chung cho các lỗi Spring MVC còn lại: 404, 405, 415, JSON hỏng, ... */
	@Override
	protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
			HttpStatusCode statusCode, WebRequest request) {
		ErrorCode code = ex instanceof HttpMessageNotReadableException ? ErrorCode.MALFORMED_REQUEST
				: ErrorCode.forHttpStatus(statusCode.value());
		if (statusCode.is5xxServerError()) {
			log.error("Lỗi hạ tầng khi xử lý {}", pathOf(request), ex);
		}
		return respond(code, null, List.of(), headers, request);
	}

	// ---------------------------------------------------------------- dựng phản hồi

	private ResponseEntity<Object> validationFailed(List<ConstraintViolationInfo> infos, HttpHeaders headers,
			WebRequest request) {
		List<FieldErrorItem> errors = infos.stream().map(ConstraintReasonMapper::map).map(this::withMessage).toList();
		return respond(ErrorCode.VALIDATION_FAILED, null, errors, headers, request);
	}

	private FieldErrorItem withMessage(FieldErrorItem item) {
		String template = message("validation." + item.reason(), "Giá trị không hợp lệ");
		return item.withMessage(MessageTemplates.fill(template, item.params()));
	}

	private ResponseEntity<Object> respond(ErrorCodeSpec code, String detail, List<FieldErrorItem> errors,
			HttpHeaders headers, WebRequest request) {
		String resolvedDetail = detail != null ? detail : message(code.messageKey(), null);
		ApiError body = ApiErrorFactory.create(code, resolvedDetail, pathOf(request), traceIdOf(request), Instant.now(),
				errors);
		HttpHeaders out = new HttpHeaders();
		if (headers != null) {
			out.putAll(headers);
		}
		out.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
		return new ResponseEntity<>(body, out, HttpStatusCode.valueOf(code.httpStatus()));
	}

	private String message(String key, String fallback) {
		return messages.getMessage(key, null, fallback, LocaleContextHolder.getLocale());
	}

	// ---------------------------------------------------------------- chuyển lỗi framework → ConstraintViolationInfo

	private static ConstraintViolationInfo fromFieldError(String field, FieldError fe) {
		return new ConstraintViolationInfo(field, fe.getCode(), attributesOf(fe),
				ConstraintReasonMapper.sizeOf(fe.getRejectedValue()));
	}

	private static ConstraintViolationInfo fromViolation(String field, ConstraintViolation<?> cv) {
		return new ConstraintViolationInfo(field,
				cv.getConstraintDescriptor().getAnnotation().annotationType().getSimpleName(),
				cv.getConstraintDescriptor().getAttributes(), ConstraintReasonMapper.sizeOf(cv.getInvalidValue()));
	}

	private static Map<String, Object> attributesOf(ObjectError error) {
		try {
			return error.unwrap(ConstraintViolation.class).getConstraintDescriptor().getAttributes();
		}
		catch (IllegalArgumentException notAViolation) {
			return Map.of();
		}
	}

	private static ConstraintViolation<?> unwrapViolation(ParameterValidationResult result,
			MessageSourceResolvable error) {
		try {
			return result.unwrap(error, ConstraintViolation.class);
		}
		catch (IllegalArgumentException notAViolation) {
			return null;
		}
	}

	private static String lastCode(MessageSourceResolvable error) {
		String[] codes = error.getCodes();
		return (codes == null || codes.length == 0) ? null : codes[codes.length - 1];
	}

	private static String pathOf(WebRequest request) {
		if (request instanceof ServletWebRequest swr) {
			return swr.getRequest().getRequestURI();
		}
		return null;
	}

	private static String traceIdOf(WebRequest request) {
		if (request instanceof ServletWebRequest swr) {
			HttpServletRequest raw = swr.getRequest();
			if (raw.getAttribute(TraceIdFilter.ATTRIBUTE) instanceof String id) {
				return id;
			}
		}
		return UUID.randomUUID().toString();
	}

}
