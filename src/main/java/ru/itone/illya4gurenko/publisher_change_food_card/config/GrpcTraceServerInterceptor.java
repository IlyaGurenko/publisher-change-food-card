package ru.itone.illya4gurenko.publisher_change_food_card.config;

import io.grpc.Context;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import lombok.RequiredArgsConstructor;
import net.devh.boot.grpc.server.interceptor.GrpcGlobalServerInterceptor;
import org.springframework.stereotype.Component;

/**
 * Извлекает W3C traceparent/tracestate из входящих gRPC Metadata и передаёт
 * {@link Span.Builder} в сервис через gRPC Context, чтобы серверный span
 * стал частью того же трейса, что и клиентский вызов.
 */
@GrpcGlobalServerInterceptor
@Component
@RequiredArgsConstructor
public class GrpcTraceServerInterceptor implements ServerInterceptor {

    public static final Context.Key<Span.Builder> SPAN_BUILDER_KEY =
            Context.key("itone.trace.span.builder");

    private static final Propagator.Getter<Metadata> METADATA_GETTER = (carrier, key) -> {
        if (carrier == null || key == null) {
            return null;
        }
        return carrier.get(Metadata.Key.of(key, Metadata.ASCII_STRING_MARSHALLER));
    };

    private final Propagator propagator;
    private final Tracer tracer;

    @Override
    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
            ServerCall<ReqT, RespT> call,
            Metadata headers,
            ServerCallHandler<ReqT, RespT> next) {

        Span.Builder spanBuilder = propagator.extract(headers, METADATA_GETTER);
        if (spanBuilder == null) {
            spanBuilder = tracer.spanBuilder();
        }

        Context grpcContext = Context.current().withValue(SPAN_BUILDER_KEY, spanBuilder);
        Context previous = grpcContext.attach();
        try {
            return next.startCall(call, headers);
        } finally {
            grpcContext.detach(previous);
        }
    }
}
