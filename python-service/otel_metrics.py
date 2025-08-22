from opentelemetry.sdk.metrics import MeterProvider, Meter
from opentelemetry import metrics
from opentelemetry.sdk.resources import Resource
from opentelemetry.exporter.otlp.proto.grpc.metric_exporter import OTLPMetricExporter
from opentelemetry.sdk.metrics.export import PeriodicExportingMetricReader
from opentelemetry.semconv.resource import ResourceAttributes

# Name
resource = Resource.create({ ResourceAttributes.SERVICE_NAME: "ht-python-service" })

# Metrics
exporter = OTLPMetricExporter(endpoint="http://ht-otel-collector:4317", insecure=True)
reader = PeriodicExportingMetricReader(exporter=exporter, export_interval_millis=10000)
meterProvider = MeterProvider(resource=resource, metric_readers=[reader])
metrics.set_meter_provider(meterProvider)
meter: Meter = metrics.get_meter("ht-python-meter")

compute_request_counter = meter.create_counter(
    name="app_compute-request-counter",
    description="Counts the number of compute requests",
    unit="1"
)

__all__ = ["compute_request_counter"]
