package ru.malov.tournament;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.transaction.annotation.Transactional;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = {
        "spring.cache.type=none",
        "spring.datasource.url=jdbc:tc:postgresql:18:///tourneyhub",
        "bracket.service.url=http://127.0.0.1:0"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@Transactional
public @interface IntegrationTest {
}
