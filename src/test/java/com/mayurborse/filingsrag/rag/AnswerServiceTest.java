package com.mayurborse.filingsrag.rag;

import java.util.List;

import com.mayurborse.filingsrag.support.FakeChatModel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.document.Document;

import static com.mayurborse.filingsrag.support.TestFilings.ACME;
import static com.mayurborse.filingsrag.support.TestFilings.chunk;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Exercise 4. Retrieval is mocked and the chat model is a fake that records the prompt, so this
 * exercise does not depend on 1 to 3. Run with: ./gradlew test -Pex=ex4
 */
@Tag("ex4")
@DisplayName("Exercise 4: AnswerService")
class AnswerServiceTest {

    private static final String QUESTION = "How many employees does Acme have?";

    private final RetrievalService retrieval = mock(RetrievalService.class);
    private final FakeChatModel model = new FakeChatModel();
    private AnswerService answers;

    private final List<Document> twoChunks = List.of(
            chunk(ACME, "Item 1. Business", 4, "Acme had approximately 4,200 full-time employees."),
            chunk(ACME, "Item 2. Properties", 9, "Acme is headquartered in Mojave, California."));

    @BeforeEach
    void setUp() {
        answers = new AnswerService(retrieval, ChatClient.builder(model));
    }

    private void retrievalReturns(List<Document> chunks) {
        when(retrieval.retrieve(any(), any(), any())).thenReturn(chunks);
    }

    @Test
    void nothingRetrievedMeansIDontKnowWithoutCallingTheModel() {
        retrievalReturns(List.of());

        AskResponse response = answers.ask(QUESTION, "ACME", null);

        assertThat(response.answer()).isEqualTo(AnswerService.I_DONT_KNOW);
        assertThat(response.citations()).isEmpty();
        assertThat(model.prompts()).as("the model must not be called").isEmpty();
    }

    @Test
    void passesQuestionCompanyAndTopKToRetrieval() {
        retrievalReturns(twoChunks);

        answers.ask(QUESTION, "ACME", 3);

        verify(retrieval).retrieve(QUESTION, "ACME", 3);
    }

    @Test
    void userMessageHasTheQuestionAndTheNumberedChunks() {
        retrievalReturns(twoChunks);

        answers.ask(QUESTION, null, null);

        Prompt prompt = model.lastPrompt();
        assertThat(prompt).isNotNull();
        String user = prompt.getUserMessage().getText();
        assertThat(user).contains(QUESTION);
        assertThat(user).contains("[1]", "[2]");
        assertThat(user).contains("Acme had approximately 4,200 full-time employees.");
        assertThat(user).contains("Acme is headquartered in Mojave, California.");
        assertThat(user.indexOf("4,200")).as("chunk [1] comes before chunk [2]").isLessThan(user.indexOf("Mojave"));
        assertThat(user).as("label chunks with company and section").contains("Acme Rockets Corp", "Item 2. Properties");
    }

    @Test
    void systemMessageSetsTheRules() {
        retrievalReturns(twoChunks);

        answers.ask(QUESTION, null, null);

        String system = model.lastPrompt().getSystemMessage().getText();
        assertThat(system).as("system prompt is still the TODO placeholder").doesNotContain("TODO");
        assertThat(system).as("tell the model what to say when the context has no answer")
                .containsIgnoringCase("I don't know");
        assertThat(system).as("tell the model how to cite, for example [2]").contains("[");
    }

    @Test
    void returnsTheModelAnswerTrimmed() {
        retrievalReturns(twoChunks);
        model.replyWith("  Acme had about 4,200 full-time employees [1].  \n");

        assertThat(answers.ask(QUESTION, null, null).answer()).isEqualTo("Acme had about 4,200 full-time employees [1].");
    }

    @Test
    void citesOnlyTheChunksTheAnswerRefersTo() {
        retrievalReturns(twoChunks);
        model.replyWith("Acme is based in Mojave [2].");

        List<Citation> citations = answers.ask(QUESTION, null, null).citations();

        assertThat(citations).hasSize(1);
        Citation c = citations.get(0);
        assertThat(c.n()).isEqualTo(2);
        assertThat(c.company()).isEqualTo("ACME");
        assertThat(c.section()).isEqualTo("Item 2. Properties");
        assertThat(c.source()).isEqualTo("acme-10k-2026.htm");
        assertThat(c.chunkIndex()).isEqualTo(9);
        assertThat(c.text()).isEqualTo("Acme is headquartered in Mojave, California.");
    }

    @Test
    void understandsMarkersWithSeveralNumbers() {
        retrievalReturns(twoChunks);
        model.replyWith("About 4,200 people work at Acme in Mojave [1, 2].");

        assertThat(answers.ask(QUESTION, null, null).citations()).extracting(Citation::n).containsExactly(1, 2);
    }

    @Test
    void answerWithoutMarkersCitesEveryRetrievedChunk() {
        retrievalReturns(twoChunks);
        model.replyWith("Acme had about 4,200 full-time employees.");

        assertThat(answers.ask(QUESTION, null, null).citations()).extracting(Citation::n).containsExactly(1, 2);
    }

    @Test
    void markerOutsideTheChunkListIsIgnored() {
        retrievalReturns(twoChunks);
        model.replyWith("Acme had about 4,200 full-time employees [1] [7].");

        assertThat(answers.ask(QUESTION, null, null).citations()).extracting(Citation::n).containsExactly(1);
    }

    @Test
    void modelSayingIDontKnowCitesNothing() {
        retrievalReturns(twoChunks);
        model.replyWith("I don't know. The ingested filings do not answer that question.");

        AskResponse response = answers.ask("What is Acme's favorite color?", null, null);

        assertThat(response.answer()).startsWith("I don't know");
        assertThat(response.citations()).isEmpty();
    }
}
