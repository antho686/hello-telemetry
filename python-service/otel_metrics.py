from opentelemetry.sdk.metrics import MeterProvider, Meter
from opentelemetry.sdk.trace import TracerProvider, Tracer
from opentelemetry import metrics, trace
from opentelemetry.sdk.resources import Resource
from opentelemetry.exporter.otlp.proto.grpc.metric_exporter import OTLPMetricExporter
from opentelemetry.exporter.otlp.proto.grpc.trace_exporter import OTLPSpanExporter
from opentelemetry.sdk.metrics.export import PeriodicExportingMetricReader
from opentelemetry.sdk.trace.export import BatchSpanProcessor
from opentelemetry.semconv.resource import ResourceAttributes
from opentelemetry.trace.propagation.tracecontext import TraceContextTextMapPropagator

# Name
resource = Resource.create({ ResourceAttributes.SERVICE_NAME: "ht-python-service" })

# Metrics
def get_metrics_meter():
    exporter = OTLPMetricExporter(endpoint="http://ht-otel-collector:4317", insecure=True)
    reader = PeriodicExportingMetricReader(exporter=exporter, export_interval_millis=10000)
    meter_provider = MeterProvider(resource=resource, metric_readers=[reader])
    metrics.set_meter_provider(meter_provider)

    return metrics.get_meter(__name__)

meter: Meter = get_metrics_meter()

compute_request_counter = meter.create_counter(
    name="app_compute-request-counter",
    description="Counts the number of compute requests",
    unit="1"
)

# Tracing
def get_tracer():
    span_exporter = OTLPSpanExporter(endpoint="http://ht-otel-collector:4317", insecure=True)
    span_processor = BatchSpanProcessor(span_exporter)
    tracer_provider = TracerProvider(resource=resource)
    tracer_provider.add_span_processor(span_processor)
    trace.set_tracer_provider(tracer_provider)

    return trace.get_tracer(__name__)

def extract_trace_context_from_headers(headers):
    """Extract trace context from incoming HTTP headers."""
    return TraceContextTextMapPropagator().extract(carrier=headers)

tracer: Tracer = get_tracer()

__all__ = ["compute_request_counter", "tracer", "extract_trace_context_from_headers"]
