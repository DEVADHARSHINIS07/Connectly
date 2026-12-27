package com.connectly.connectly.crypto;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class E2eeEnvelopeTest {
    private static final String VALID = "e2ee:v1:1:2:AAAAAAAAAAAAAAAA:AAAAAAAAAAAAAAAAAAAAAA";

    @Test
    void parsesKeyIds() {
        E2eeEnvelope e = E2eeEnvelope.parse(VALID);
        assertEquals(1, e.senderKeyId());
        assertEquals(2, e.recipientKeyId());
    }

    @Test
    void rejectsPlaintextAndMalformedValues() {
        for (String bad : new String[]{null, "", "hello", "e2ee:v1:1:2:AAAA:AAAA",
                "e2ee:v1:x:2:AAAAAAAAAAAAAAAA:AAAAAAAAAAAAAAAAAAAAAA", VALID + ":extra", VALID + "!"}) {
            assertThrows(IllegalArgumentException.class, () -> E2eeEnvelope.parse(bad), String.valueOf(bad));
        }
    }
}
