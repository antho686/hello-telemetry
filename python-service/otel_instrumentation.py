import logging

from opentelemetry.sdk.metrics import Meter
from opentelemetry.sdk.trace import Tracer
from opentelemetry import metrics, trace
from opentelemetry.sdk.resources import Resource
from opentelemetry.semconv.resource import ResourceAttributes

# Name
resource = Resource.create({ ResourceAttributes.SERVICE_NAME: "ht-python-service" })

# Metrics
def get_metrics_meter():
    return metrics.get_meter(__name__)

meter: Meter = get_metrics_meter()

compute_request_counter = meter.create_counter(
    name="app_compute-request-counter",
    description="Counts the number of compute requests",
    unit="1"
)

# Tracing
def get_tracer():
    return trace.get_tracer(__name__)

tracer: Tracer = get_tracer()

# Logging
def get_logger():
    _logger = logging.getLogger(__name__)
    _logger.setLevel(logging.INFO)

    return _logger

logger: logging.Logger = get_logger()

__all__ = ["compute_request_counter", "tracer", "logger"]
