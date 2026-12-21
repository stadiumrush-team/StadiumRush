package com.stadiumrush.lab;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabase;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

import static org.assertj.core.api.Assertions.assertThat;

// Montre que les failles sont réelles et exploitables
class InjectionControllerTest {

    private EmbeddedDatabase database;
    private InjectionController controller;

    @BeforeEach
    void setUp() {
        database = new EmbeddedDatabaseBuilder().setType(EmbeddedDatabaseType.H2).generateUniqueName(true).build();
        JdbcTemplate jdbc = new JdbcTemplate(database);
        jdbc.execute("CREATE TABLE users (id INT, name VARCHAR(50))");
        jdbc.execute("INSERT INTO users VALUES (1, 'amine'), (2, 'sara')");
        controller = new InjectionController(jdbc);
    }

    @AfterEach
    void tearDown() {
        database.shutdown();
    }

    @Test
    void normalSearchReturnsOneUser() {
        assertThat(controller.findUser("amine")).hasSize(1);
    }

    @Test
    void sqlInjectionReturnsAllUsers() {
        assertThat(controller.findUser("x' OR '1'='1")).hasSize(2);
    }

    @Test
    void scriptIsReturnedWithoutEscaping() {
        assertThat(controller.hello("<script>alert(1)</script>")).contains("<script>alert(1)</script>");
    }
}
