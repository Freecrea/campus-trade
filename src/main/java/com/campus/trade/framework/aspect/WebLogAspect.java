package com.campus.trade.framework.aspect;

import com.campus.trade.framework.security.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 统一请求日志切面
 * 面试说明：@Around 环绕通知统计接口耗时，异常分支记录后必须原样抛出，
 * 否则 @Transactional 收不到异常就不会回滚。
 */
@Slf4j
@Aspect
@Component
public class WebLogAspect {

    /** 只切 Controller 层，不切入 Service/Mapper，避免日志噪音 */
    @Pointcut("within(@org.springframework.web.bind.annotation.RestController *)")
    public void restController() {
    }

    @Around("restController()")
    public Object around(ProceedingJoinPoint point) throws Throwable {
        long start = System.currentTimeMillis();
        HttpServletRequest request = currentRequest();
        String httpMethod = request == null ? "-" : request.getMethod();
        String uri = request == null ? point.getSignature().toShortString() : request.getRequestURI();
        String user = currentUser();

        try {
            Object result = point.proceed();
            log.info("[{}] {} user={} cost={}ms", httpMethod, uri, user, System.currentTimeMillis() - start);
            return result;
        } catch (Throwable e) {
            log.warn("[{}] {} user={} cost={}ms error={}: {}",
                    httpMethod, uri, user, System.currentTimeMillis() - start,
                    e.getClass().getSimpleName(), e.getMessage());
            // 必须重新抛出，保证事务回滚与全局异常处理正常生效
            throw e;
        }
    }

    private HttpServletRequest currentRequest() {
        var attrs = RequestContextHolder.getRequestAttributes();
        return attrs instanceof ServletRequestAttributes sra ? sra.getRequest() : null;
    }

    private String currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()
                || auth instanceof AnonymousAuthenticationToken) {
            return "anonymous";
        }
        if (auth.getPrincipal() instanceof LoginUser loginUser) {
            return String.valueOf(loginUser.getUserId());
        }
        return String.valueOf(auth.getPrincipal());
    }
}
