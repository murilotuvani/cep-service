package br.com.cep.service;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(CepController.class)
class CepControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    CepRepository repository;

    @Test
    void retornaDocumentoDoCep() throws Exception {
        Document doc = new Document("cep", "01001000").append("tipo", "LOGRADOURO").append("logNu", 1);
        when(repository.findByCep("01001000")).thenReturn(Optional.of(doc));

        mvc.perform(get("/01001000"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.cep").value("01001000"))
                .andExpect(jsonPath("$.tipo").value("LOGRADOURO"))
                .andExpect(jsonPath("$.logNu").value(1));
    }

    @Test
    void cepInexistenteRetorna404() throws Exception {
        when(repository.findByCep("00000000")).thenReturn(Optional.empty());

        mvc.perform(get("/00000000")).andExpect(status().isNotFound());
    }

    @Test
    void caminhoForaDoFormatoRetorna404() throws Exception {
        mvc.perform(get("/123")).andExpect(status().isNotFound());
        mvc.perform(get("/01001-000")).andExpect(status().isNotFound());
    }
}
