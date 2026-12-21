package com.stadiumrush.lab;

import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.w3c.dom.Document;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

// VULNÉRABLE EXPRÈS (TP SonarQube) : injections et XSS. Ne jamais déployer.
@RestController
public class InjectionController {

    private final JdbcTemplate jdbc;

    public InjectionController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Injection SQL : le paramètre est collé dans la requête
    @GetMapping("/lab/users")
    public List<Map<String, Object>> findUser(@RequestParam String name) {
        return jdbc.queryForList("SELECT id, name FROM users WHERE name = '" + name + "'");
    }

    // XSS réfléchi : le paramètre est renvoyé en HTML sans être échappé
    @GetMapping(value = "/lab/hello", produces = MediaType.TEXT_HTML_VALUE)
    public String hello(@RequestParam String name) {
        return "<h1>Bonjour " + name + "</h1>";
    }

    // Injection de commande : le paramètre est passé au shell
    @GetMapping("/lab/ping")
    public int ping(@RequestParam String host) throws Exception {
        return new ProcessBuilder("sh", "-c", "ping -c 1 " + host).start().waitFor();
    }

    // Traversée de répertoires : ../ permet de sortir du dossier
    @GetMapping("/lab/files")
    public String readFile(@RequestParam String file) throws Exception {
        return Files.readString(Path.of("/var/stadiumrush/" + file));
    }

    // XXE : les entités externes du XML sont acceptées
    @PostMapping("/lab/xml")
    public String parseXml(@RequestBody String xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        Document document = factory.newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        return document.getDocumentElement().getTextContent();
    }
}
