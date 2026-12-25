package com.google.android.datatransport.runtime;

import android.content.Context;
import com.google.android.datatransport.Encoding;
import com.google.android.datatransport.Event;
import com.google.android.datatransport.Transformer;
import com.google.android.datatransport.Transport;
import com.google.android.datatransport.TransportFactory;

public final class TransportRuntime {
    private static final Transport<?> NO_OP_TRANSPORT = new Transport<Object>() {
        @Override
        public void send(Event<Object> event) {}
    };

    private static final TransportFactory NO_OP_FACTORY = new TransportFactory() {
        @Override
        @SuppressWarnings("unchecked")
        public <T> Transport<T> getTransport(
                String name,
                Class<T> payloadType,
                Encoding payloadEncoding,
                Transformer<T, byte[]> payloadTransformer) {
            return (Transport<T>) NO_OP_TRANSPORT;
        }
    };

    private static final TransportRuntime INSTANCE = new TransportRuntime();

    private TransportRuntime() {}

    public static void initialize(Context applicationContext) {}

    public static TransportRuntime getInstance() {
        return INSTANCE;
    }

    public TransportFactory newFactory(Destination destination) {
        return NO_OP_FACTORY;
    }
}
