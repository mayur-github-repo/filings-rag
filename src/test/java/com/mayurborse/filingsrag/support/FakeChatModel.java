package com.mayurborse.filingsrag.support;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;

/** Stub chat model: records every prompt and answers with a canned reply. */
public class FakeChatModel implements ChatModel {

    private final List<Prompt> prompts = new ArrayList<>();
    private Function<Prompt, String> reply = prompt -> "Canned answer [1].";

    public FakeChatModel replyWith(String text) {
        this.reply = prompt -> text;
        return this;
    }

    public FakeChatModel replyWith(Function<Prompt, String> reply) {
        this.reply = reply;
        return this;
    }

    public List<Prompt> prompts() {
        return prompts;
    }

    public Prompt lastPrompt() {
        return prompts.isEmpty() ? null : prompts.get(prompts.size() - 1);
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        prompts.add(prompt);
        return new ChatResponse(List.of(new Generation(new AssistantMessage(reply.apply(prompt)))));
    }
}
