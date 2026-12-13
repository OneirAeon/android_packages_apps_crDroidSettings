/* Licensed under the Apache License, Version 2.0. */
package com.crdroid.settings.fragments.misc;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/** Bounded SAF input; server-side validation remains authoritative. */
final class AttestationFile {
    static final int PROFILE_LIMIT = 64 * 1024;
    static final int KEYBOX_LIMIT = 256 * 1024;

    private AttestationFile() {}

    static String read(InputStream input, int limit) throws IOException {
        if (input == null) throw new IOException("No input stream");
        byte[] bytes = input.readNBytes(limit + 1);
        try {
            if (bytes.length > limit) throw new IOException("File too large");
            return StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes)).toString();
        } finally {
            java.util.Arrays.fill(bytes, (byte) 0);
        }
    }
}
