package io.github.mmpataki.activetraceid;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.slf4j.MDC;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ActiveTraceIdFilterTest {

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    void filterSetsMdcAndRequestAttributeForLAndDFlags() throws ServletException, IOException {
        ActiveTraceIdFilter filter = new ActiveTraceIdFilter();
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);

        when(request.getHeader("X-Trace-Id")).thenReturn("abc-123-LD");
        when(response.containsHeader("X-Trace-Id")).thenReturn(false);

        filter.doFilter(request, response, (req, res) -> {
            assertEquals("abc-123-LD", MDC.get("traceId"));
            assertEquals("true", MDC.get("traceDebugEnabled"));
            assertEquals("true", MDC.get("traceRouteDebugBinary"));

            Object attr = req.getAttribute("activeTraceId");
            assertNotNull(attr);
            assertTrue(attr instanceof ActiveTraceId);
        });

        verify(response).setHeader("X-Trace-Id", "abc-123-LD");
        assertNull(MDC.get("traceId"));
        assertNull(MDC.get("traceDebugEnabled"));
        assertNull(MDC.get("traceRouteDebugBinary"));
    }

    @Test
    void filterGeneratesTraceIdWhenMissing() throws ServletException, IOException {
        ActiveTraceIdFilter filter = new ActiveTraceIdFilter();
        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);

        when(request.getHeader("X-Trace-Id")).thenReturn(null);
        when(response.containsHeader("X-Trace-Id")).thenReturn(false);

        filter.doFilter(request, response, (req, res) -> {
            String traceIdFromMdc = MDC.get("traceId");
            assertNotNull(traceIdFromMdc);
            assertFalseLikeUuid(traceIdFromMdc);
        });

        ArgumentCaptor<String> generatedTraceId = ArgumentCaptor.forClass(String.class);
        verify(response).setHeader(org.mockito.ArgumentMatchers.eq("X-Trace-Id"), generatedTraceId.capture());
        assertFalseLikeUuid(generatedTraceId.getValue());
    }

    private static void assertFalseLikeUuid(String value) {
        assertEquals(36, value.length());
        assertEquals('-', value.charAt(8));
        assertEquals('-', value.charAt(13));
        assertEquals('-', value.charAt(18));
        assertEquals('-', value.charAt(23));
    }
}
