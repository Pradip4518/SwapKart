package com.swapkart;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class TiDbProfileConfigTest {

    @Test
    @DisplayName("application-tidb.yml enforces TLS VERIFY_IDENTITY, TiDBDialect, non-destructive DDL, no demo seed, and no hardcoded password")
    void testTiDbProfileConfigurationSafety() throws IOException {
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();
        List<PropertySource<?>> sources = loader.load("tidb", new ClassPathResource("application-tidb.yml"));
        assertThat(sources).isNotEmpty();
        PropertySource<?> ps = sources.get(0);

        String url = String.valueOf(ps.getProperty("spring.datasource.url"));
        assertThat(url)
                .contains("${TIDB_HOST:")
                .contains("${TIDB_PORT:")
                .contains("${TIDB_DATABASE:")
                .contains("sslMode=VERIFY_IDENTITY")
                .contains("enabledTLSProtocols=TLSv1.2,TLSv1.3")
                .contains("serverTimezone=UTC")
                .doesNotContain("useSSL=false")
                .doesNotContain("verifyServerCertificate=false")
                .doesNotContain("sslMode=DISABLED");

        assertThat(ps.getProperty("spring.datasource.driver-class-name"))
                .isEqualTo("com.mysql.cj.jdbc.Driver");
        assertThat(String.valueOf(ps.getProperty("spring.datasource.username")))
                .contains("${TIDB_USERNAME:");
        // Password must come strictly from TIDB_PASSWORD with no hardcoded fallback
        assertThat(String.valueOf(ps.getProperty("spring.datasource.password")))
                .isEqualTo("${TIDB_PASSWORD}");

        // Non-destructive DDL (never create / create-drop / drop-and-create)
        String ddl = String.valueOf(ps.getProperty("spring.jpa.hibernate.ddl-auto"));
        assertThat(ddl)
                .contains("update")
                .doesNotContain("create-drop")
                .doesNotContain("drop-and-create");
        assertThat(ddl).doesNotMatch(".*[:=]create\\b.*");

        assertThat(ps.getProperty("spring.jpa.properties.hibernate.dialect"))
                .isEqualTo("org.hibernate.dialect.TiDBDialect");
        assertThat(ps.getProperty("spring.jpa.show-sql")).isEqualTo(false);
        assertThat(String.valueOf(ps.getProperty("app.seed.demo-data")))
                .isEqualTo("${SWAPKART_SEED_DEMO_DATA:false}");
    }

    @Test
    @DisplayName("Existing H2 and test profiles remain intact and unchanged")
    void testH2AndTestProfilesPreserved() throws IOException {
        YamlPropertySourceLoader loader = new YamlPropertySourceLoader();

        PropertySource<?> h2 = loader.load("h2", new ClassPathResource("application-h2.yml")).get(0);
        assertThat(String.valueOf(h2.getProperty("spring.datasource.url"))).contains("jdbc:h2:file:./data/swapkart-dev");
        assertThat(h2.getProperty("spring.jpa.properties.hibernate.dialect")).isEqualTo("org.hibernate.dialect.H2Dialect");
        assertThat(String.valueOf(h2.getProperty("app.seed.demo-data"))).isEqualTo("${SWAPKART_SEED_DEMO_DATA:true}");

        PropertySource<?> test = loader.load("test", new ClassPathResource("application-test.yml")).get(0);
        assertThat(String.valueOf(test.getProperty("spring.datasource.url"))).contains("jdbc:h2:mem:swapkart-test");
        assertThat(test.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("create-drop");
    }
}
