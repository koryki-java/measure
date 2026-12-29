package ai.koryki.measure.generator;

import ai.koryki.antlr.Message;

final class MeasureText {

    private static final String BUNDLE = "ai.koryki.measure.generator.messages";

    private MeasureText() {}

    static Message of(String key, Object... values) {
        return new Message(BUNDLE, key, Message.texts(values));
    }
}
