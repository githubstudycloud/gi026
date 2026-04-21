package com.enterprise.web.aspect;

import com.enterprise.common.annotation.OperationLog;
import com.enterprise.common.constant.AppConstants;
import com.enterprise.common.utils.JsonUtils;
import com.enterprise.security.model.JwtAuthenticationToken;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.MDC;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.time.Duration;
import java.time.Instant;

/**
 * AOP aspect for operation logging.
 */
@Slf4j
@Aspect
@Component
public class OperationLogAspect {

    @Around("@annotation(com.enterprise.common.annotation.OperationLog) || @within(com.enterprise.common.annotation.OperationLog)")
    public Object log(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        Method method = sig.getMethod();
        OperationLog opLog = method.getAnnotation(OperationLog.class);
        if (opLog == null) {
            opLog = pjp.getTarget().getClass().getAnnotation(OperationLog.class);
        }

        String userId = getCurrentUserId();
        String traceId = MDC.get(AppConstants.MDC_TRACE_ID);
        String module = opLog.module();
        String action = opLog.action().isBlank() ? method.getName() : opLog.action();

        Instant start = Instant.now();
        Object result = null;
        String errorMsg = null;

        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable t) {
            errorMsg = t.getMessage();
            throw t;
        } finally {
            long elapsed = Duration.between(start, Instant.now()).toMillis();
            String params = opLog.recordParams() ? safeSerialize(pjp.getArgs()) : "-";
            String resultStr = (opLog.recordResult() && result != null) ? safeSerialize(result) : "-";

            if (errorMsg != null) {
                log.warn("[OP] traceId={} userId={} module={} action={} elapsed={}ms params={} error={}",
                        traceId, userId, module, action, elapsed, params, errorMsg);
            } else {
                log.info("[OP] traceId={} userId={} module={} action={} elapsed={}ms params={} result={}",
                        traceId, userId, module, action, elapsed, params, resultStr);
            }
        }
    }

    private String getCurrentUserId() {
        try {
            var auth = SecurityContextHolder.getContext().getAuthentication();
            if (auth instanceof JwtAuthenticationToken token) {
                return String.valueOf(token.getUserId());
            }
        } catch (Exception ignored) {}
        return "anonymous";
    }

    private String safeSerialize(Object obj) {
        try {
            return JsonUtils.toJson(obj);
        } catch (Exception e) {
            return obj.toString();
        }
    }
}
