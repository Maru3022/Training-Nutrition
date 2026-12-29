package com.example.trainingnutrition.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class GatewayTrustFilterTest {

    @Test
    void rejectsDirectApiRequestWithoutGatewaySecret() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/nutrition");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        new GatewayTrustFilter("gateway-secret").doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertEquals(null, chain.getRequest());
    }

    @Test
    void acceptsApiRequestWithValidGatewaySecret() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/nutrition");
        request.addHeader("X-Internal-Gateway-Secret", "gateway-secret");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        new GatewayTrustFilter("gateway-secret").doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void allowsHealthProbeWithoutGatewaySecret() throws Exception {
        var request = new MockHttpServletRequest("GET", "/actuator/health/liveness");
        var response = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        new GatewayTrustFilter("gateway-secret").doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void rejectsApiRequestWhenGatewaySecretIsNotConfigured() throws Exception {
        var request = new MockHttpServletRequest("GET", "/api/nutrition");
        request.addHeader("X-Internal-Gateway-Secret", "anything");
        var response = new MockHttpServletResponse();

        new GatewayTrustFilter(" ").doFilter(request, response, new MockFilterChain());

        assertEquals(403, response.getStatus());
    }
}
