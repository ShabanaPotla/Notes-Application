package org.example.notes.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** REQ-004.1, REQ-004.2: branches of the id check, without a Spring context. */
class PathIdInterceptorTest {

    private final PathIdInterceptor interceptor = new PathIdInterceptor();

    private boolean run(String method, Map<String, String> variables) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/notes/x");
        if (variables != null) {
            request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE, variables);
        }
        return interceptor.preHandle(request, new MockHttpServletResponse(), new Object());
    }

    @Test
    void positiveDecimalIdsPass() {
        assertThat(run("GET", Map.of("id", "7"))).isTrue();
        assertThat(run("PUT", Map.of("id", "007"))).isTrue();
        assertThat(run("DELETE", Map.of("id", "9223372036854775807"))).isTrue();
    }

    @Test
    void invalidIdsAreRejected() {
        for (String id : new String[]{"abc", "", "0", "00", "-1", "+1", "0x1", " 1", "1 ", "١٢",
                "9223372036854775808", "99999999999999999999"}) {
            assertThatThrownBy(() -> run("GET", Map.of("id", id))).as(id).isInstanceOf(InvalidIdException.class)
                    .hasMessage("Id must be a positive whole number");
        }
    }

    @Test
    void otherMethodsPassThroughUnchecked() {
        assertThat(run("POST", Map.of("id", "abc"))).isTrue();
        assertThat(run("OPTIONS", Map.of("id", "0"))).isTrue();
    }

    @Test
    void absentVariableOrAttributePassesThrough() {
        assertThat(run("GET", Map.of())).isTrue();
        assertThat(run("GET", null)).isTrue();
    }
}
