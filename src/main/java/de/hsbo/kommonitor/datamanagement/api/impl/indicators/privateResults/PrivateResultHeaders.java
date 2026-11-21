package de.hsbo.kommonitor.datamanagement.api.impl.indicators.privateResults;

import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.*;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;
import java.util.Map;

/** Publish discovery only after authorization and complete response construction. */
@ControllerAdvice
public class PrivateResultHeaders implements ResponseBodyAdvice<Object> {
    public static final String ATTRIBUTE=PrivateResultHeaders.class.getName();
    public boolean supports(MethodParameter method,Class<? extends HttpMessageConverter<?>> converter){return true;}
    @SuppressWarnings("unchecked")
    public Object beforeBodyWrite(Object body,MethodParameter method,MediaType media,Class<? extends HttpMessageConverter<?>> converter,ServerHttpRequest request,ServerHttpResponse response) {
        if(request instanceof ServletServerHttpRequest servlet && response instanceof ServletServerHttpResponse out && out.getServletResponse().getStatus()==200) {
            Object value=servlet.getServletRequest().getAttribute(ATTRIBUTE);
            if(value instanceof Map<?,?> headers)headers.forEach((key,entry)->response.getHeaders().set((String)key,(String)entry));
        }
        return body;
    }
}
