package com.google.android.datatransport;

public final class Encoding {
    private static final Encoding NO_OP = new Encoding();

    private Encoding() {}

    public static Encoding of(String name) {
        return NO_OP;
    }
}
