package com.mayurborse.filingsrag.api;

import java.util.List;

import com.mayurborse.filingsrag.filing.SampleRepository;
import com.mayurborse.filingsrag.rag.AnswerService;
import com.mayurborse.filingsrag.rag.AskResponse;
import com.mayurborse.filingsrag.rag.Citation;
import com.mayurborse.filingsrag.rag.IngestResult;
import com.mayurborse.filingsrag.rag.IngestionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RagController.class)
class RagControllerTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    IngestionService ingestion;
    @MockitoBean
    AnswerService answers;
    @MockitoBean
    SampleRepository samples;

    @Test
    void askReturnsAnswerAndCitations() throws Exception {
        when(answers.ask("How many employees?", "AAPL", 3)).thenReturn(new AskResponse("About 167,000 [1].",
                List.of(new Citation(1, "AAPL", "Item 1. Business", "aapl-10k-2026.htm", 12, 0.71, "chunk text"))));

        mvc.perform(post("/ask").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"How many employees?\",\"company\":\"AAPL\",\"topK\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("About 167,000 [1]."))
                .andExpect(jsonPath("$.citations[0].n").value(1))
                .andExpect(jsonPath("$.citations[0].section").value("Item 1. Business"));
    }

    @Test
    void askWithoutQuestionIsABadRequest() throws Exception {
        mvc.perform(post("/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void unfinishedExerciseGives501() throws Exception {
        when(answers.ask(any(), any(), any())).thenThrow(new UnsupportedOperationException("TODO exercise 4"));

        mvc.perform(post("/ask").contentType(MediaType.APPLICATION_JSON).content("{\"question\":\"q\"}"))
                .andExpect(status().isNotImplemented())
                .andExpect(jsonPath("$.detail").value("TODO exercise 4"));
    }

    @Test
    void ingestWithoutBodyIngestsEverything() throws Exception {
        when(ingestion.ingestSamples(List.of()))
                .thenReturn(List.of(new IngestResult("AAPL", "aapl-10k-2026.htm", 25, 240)));

        mvc.perform(post("/ingest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ingested[0].ticker").value("AAPL"))
                .andExpect(jsonPath("$.ingested[0].chunks").value(240));
    }
}
