package pl.apiraszewski.app.teryt.geocoding.client.nominatim.client.request;

import org.junit.jupiter.api.Test;
import pl.apiraszewski.app.teryt.geocoding.client.nominatim.client.request.paramhelper.QueryParameter;

import static org.assertj.core.api.Assertions.assertThat;

class QueryParameterAnnotationHandlerTest {

    static class TestQuery {
        @QueryParameter("q=%s")
        private final String query;

        @QueryParameter("format=%s")
        private final String format = "json";

        TestQuery(String query) {
            this.query = query;
        }
    }

    @Test
    void shouldUrlEncodeAmpersandsEqualsAndSpacesInQueryParameters() {
        TestQuery query = new TestQuery("Warszawa&admin=true foo/bar");

        String result = QueryParameterAnnotationHandler.process(query);

        assertThat(result).contains("q=Warszawa%26admin%3Dtrue+foo%2Fbar");
        assertThat(result).contains("&format=json");
        assertThat(result).doesNotContain("&admin=true");
    }
}
