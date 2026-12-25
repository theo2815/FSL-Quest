package com.google.android.datatransport;

public final class Event<T> {
    private static final Event<?> NO_OP = new Event<>();

    private Event() {}

    @SuppressWarnings("unchecked")
    public static <T> Event<T> ofData(T payload) {
        return (Event<T>) NO_OP;
    }
}
